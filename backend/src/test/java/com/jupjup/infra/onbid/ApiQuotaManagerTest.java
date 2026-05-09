package com.jupjup.infra.onbid;

import com.jupjup.infra.onbid.exception.ApiQuotaExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * ApiQuotaManager 단위 테스트.
 */
class ApiQuotaManagerTest {

    private ApiQuotaManager quotaManager;

    @BeforeEach
    void setUp() {
        quotaManager = new ApiQuotaManager();
        ReflectionTestUtils.setField(quotaManager, "dailyLimit", 5); // 테스트용 소규모 한도
    }

    @Test
    @DisplayName("한도 이하 호출 시 정상 처리")
    void checkQuota_underLimit_noException() {
        // 5번까지 정상
        for (int i = 0; i < 5; i++) {
            quotaManager.checkQuota();
        }
        assertThat(quotaManager.getCurrentCount()).isEqualTo(5);
        assertThat(quotaManager.getQuotaLeft()).isEqualTo(0);
    }

    @Test
    @DisplayName("한도 초과 시 ApiQuotaExceededException 발생")
    void checkQuota_overLimit_throwsException() {
        // 5번 소진
        for (int i = 0; i < 5; i++) {
            quotaManager.checkQuota();
        }
        // 6번째 호출 시 예외
        assertThatThrownBy(() -> quotaManager.checkQuota())
                .isInstanceOf(ApiQuotaExceededException.class)
                .hasMessageContaining("할당량");
    }

    @Test
    @DisplayName("한도 초과 후 카운터가 롤백되어 한도를 유지")
    void checkQuota_overLimit_counterNotIncremented() {
        for (int i = 0; i < 5; i++) {
            quotaManager.checkQuota();
        }
        assertThatThrownBy(() -> quotaManager.checkQuota())
                .isInstanceOf(ApiQuotaExceededException.class);

        // 롤백으로 카운터는 5로 유지
        assertThat(quotaManager.getCurrentCount()).isEqualTo(5);
        assertThat(quotaManager.getQuotaLeft()).isEqualTo(0);
    }

    @Test
    @DisplayName("resetCounter() 호출 시 카운터가 0으로 리셋")
    void resetCounter_setsCounterToZero() {
        quotaManager.checkQuota();
        quotaManager.checkQuota();
        assertThat(quotaManager.getCurrentCount()).isEqualTo(2);

        quotaManager.resetCounter();

        assertThat(quotaManager.getCurrentCount()).isEqualTo(0);
        assertThat(quotaManager.getQuotaLeft()).isEqualTo(5);
    }

    @Test
    @DisplayName("리셋 후 다시 한도만큼 호출 가능")
    void resetCounter_thenCheckQuota_worksProperly() {
        for (int i = 0; i < 5; i++) {
            quotaManager.checkQuota();
        }

        quotaManager.resetCounter();

        // 리셋 후 다시 5번 가능
        for (int i = 0; i < 5; i++) {
            quotaManager.checkQuota();
        }
        assertThat(quotaManager.getCurrentCount()).isEqualTo(5);
    }
}
