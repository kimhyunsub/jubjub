# 스케줄러 수집 상세 스펙

## 수집 주기

| 스케줄러 | cron | 대상 API | 설명 |
|---------|------|---------|------|
| collectApartmentList | `0 0 2 * * *` | getThngListByUseType | 아파트 전체 목록 upsert |
| collectItemDetails | `0 0 3 * * *` | getThngBscInfoDetail | 상세 미수집 물건 보완 |
| collectBidHistory | `0 0 10 * * *` | getThngBddprHistDetail | 당일 낙찰결과 반영 |
| collectCodes | `0 0 1 1 * *` | getOnbidSidoInfo 등 | 코드 테이블 월 1회 갱신 |

모든 cron에 `zone = "Asia/Seoul"` 필수.

---

## ItemCollectScheduler

```java
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class ItemCollectScheduler {

    private final ItemCollectService collectService;

    @Scheduled(cron = "0 0 2 * * *", zone = "Asia/Seoul")
    public void collectApartmentList() { collectService.collectApartmentList(); }

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Seoul")
    public void collectItemDetails() { collectService.collectPendingDetails(); }

    @Scheduled(cron = "0 0 10 * * *", zone = "Asia/Seoul")
    public void collectBidHistory() { collectService.collectBidHistory(); }

    @Scheduled(cron = "0 0 1 1 * *", zone = "Asia/Seoul")
    public void collectCodes() { collectService.collectCodes(); }
}
```

## ItemCollectService — 목록 수집

```java
@Service @RequiredArgsConstructor @Slf4j
public class ItemCollectService {

    private final OnbidApiClient onbidApiClient;
    private final ItemRepository itemRepository;
    private final CollectLogRepository collectLogRepository;
    private final ApiQuotaManager quotaManager;

    @Transactional
    public void collectApartmentList() {
        CollectLog clog = CollectLog.start("APARTMENT_LIST");
        int totalCount = 0;

        try {
            for (int page = 1; ; page++) {
                try { quotaManager.checkQuota(); }
                catch (ApiQuotaExceededException e) {
                    log.warn("할당량 초과 — page {}에서 중단", page);
                    break;
                }

                MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
                params.add("CTGR_HIRK_ID", "10000");
                params.add("CTGR_HIRK_ID_MID", "10200");
                params.add("pageNo", String.valueOf(page));
                params.add("numOfRows", "100");

                OnbidApiResponse<List<OnbidItemRaw>> raw = onbidApiClient.call(
                    "OnbidThngInfoInqireSvc", "getThngListByUseType",
                    params, /* type ref */);

                List<OnbidItemRaw> items = raw.getItems();
                if (items == null || items.isEmpty()) break;

                // THNG_NO 기준 upsert
                items.forEach(item -> itemRepository
                    .findByThngNo(item.getThngNo())
                    .ifPresentOrElse(
                        existing -> existing.updateFromRaw(item),
                        () -> itemRepository.save(Item.fromRaw(item))));

                totalCount += items.size();
                Thread.sleep(500); // 부하 방지
            }
            clog.success(totalCount);
        } catch (Exception e) {
            clog.fail(e.getMessage());
            log.error("목록 수집 실패", e);
        } finally {
            collectLogRepository.save(clog);
        }
    }

    // 상세 미수집 물건만 골라서 수집
    @Transactional
    public void collectPendingDetails() {
        List<Item> pending = itemRepository.findByDetailCollectedFalse();
        for (Item item : pending) {
            try {
                quotaManager.checkQuota();
                // ... API 호출 → item.updateDetail() → item.markDetailCollected()
                Thread.sleep(200);
            } catch (ApiQuotaExceededException e) { break; }
              catch (Exception e) { log.warn("상세 수집 skip: {}", item.getThngNo()); }
        }
    }

    // Cache-Aside: DB에 없으면 즉시 수집 후 저장
    @Transactional
    public ItemDetail getOrFetchDetail(String thngNo) {
        return itemRepository.findDetailByThngNo(thngNo)
            .orElseGet(() -> {
                OnbidItemDetailRaw raw = fetchFromApi(thngNo);
                Item item = itemRepository.findByThngNo(thngNo)
                    .orElseThrow(() -> new ResourceNotFoundException("물건 없음"));
                item.updateDetail(raw);
                return itemMapper.toDetail(item);
            });
    }
}
```

## CollectLog 엔티티

```java
@Entity @Table(name = "collect_log")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CollectLog {
    @Id @GeneratedValue(strategy = IDENTITY)
    private Long id;
    private String collectType;
    @Enumerated(EnumType.STRING)
    private CollectStatus status;  // RUNNING, SUCCESS, FAIL
    private Integer collectedCount;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    public static CollectLog start(String type) { ... }
    public void success(int count) { status = SUCCESS; collectedCount = count; finishedAt = now(); }
    public void fail(String msg) { status = FAIL; errorMessage = msg; finishedAt = now(); }
}
```

---

## API 할당량 관리

| 계정 | 일일 한도 |
|------|----------|
| 개발계정 | 1,000건/일 |
| 운영계정 | 100,000건/일 (활용사례 등록 후 신청) |

### ApiQuotaManager
```java
@Component
public class ApiQuotaManager {
    private final AtomicInteger dailyCount = new AtomicInteger(0);

    @Value("${onbid.api.daily-limit:900}")
    private int dailyLimit;

    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void resetCounter() { dailyCount.set(0); }

    public void checkQuota() {
        if (dailyCount.incrementAndGet() > dailyLimit)
            throw new ApiQuotaExceededException("일일 할당량 초과");
    }
}
```

### 초과 시 동작
- 스케줄러: 현재 페이지에서 중단, 다음날 이어서 수집
- Cache-Aside: 502 응답 + "잠시 후 다시 시도해주세요"

## application.yml 스케줄러 설정
```yaml
spring.task.scheduling.pool.size: 3
app:
  scheduler:
    enabled: ${SCHEDULER_ENABLED:true}  # 로컬 개발 시 false
```
