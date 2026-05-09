---
name: Code Conventions
description: 줍줍 백엔드 코드 패턴, 테스트 픽스처, 예외 처리 패턴
type: project
---

## 테스트 픽스처 패턴

Item은 @NoArgsConstructor(PROTECTED)이므로 통합 테스트에서 리플렉션으로 생성:
```java
var constructor = Item.class.getDeclaredConstructor();
constructor.setAccessible(true);
Item item = constructor.newInstance();
// 이후 Field.setAccessible(true) + field.set(item, value)로 각 필드 세팅
```
Testcontainers 설정: postgres:16-alpine, DB=jupjup_test, user=jupjup, pass=jupjup1234

## ApiResponse 팩토리 메서드

- `ApiResponse.of(data, message)` — data + message 둘 다 지정 (상세 조회 등 메시지 분기 필요 시)
- `ApiResponse.ok(data)` — 내부적으로 of(data, null) 호출
- `ApiResponse.ok()` — data 없음
- `ApiResponse.fail(message)` — success=false

## 예외 처리

- `ResourceNotFoundException(String message)` — 단독 메시지 생성자 (404)
- `ResourceNotFoundException(String resourceName, Object id)` — 내부용 (404)
- `InvalidRequestException` — 비즈니스 검증 실패 (400)
- GlobalExceptionHandler가 JubjubException, BindException, MethodArgumentTypeMismatchException 처리

## MapStruct 매핑 패턴

- Enum → String: `expression = "java(item.getStatus().name())"`
- null 방어: `expression = "java(item.getFailCount() != null ? item.getFailCount() : 0)"`
- Boolean → boolean null 방어: `expression = "java(Boolean.TRUE.equals(item.getDetailCollected()))"`
- 필드명 동일하면 @Mapping 생략 가능 (자동 매핑)

## 캐시 적용 패턴

- `@Cacheable(value = "itemDetail", key = "#thngNo")` + `@Transactional(readOnly = true)` 공존 가능
- Caffeine은 힙 내 객체 저장이므로 직렬화 불필요
- 캐시 이름 상수는 CacheConfig에서 관리 (CACHE_* 상수)
- 스케줄러에서 상세 수집 후 캐시 evict: cacheManager.getCache("itemDetail").evict(thngNo)
