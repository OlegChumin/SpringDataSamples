package demo.tx.proxy;

import demo.tx.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционные тесты proxy-based ограничений {@code @Transactional}.
 */
class ProxyAndSelfInvocationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private ProxyExposureService proxyExposureService;

    @Test
    void selfInvocationDoesNotGoThroughProxy() {
        assertThat(proxyExposureService.selfInvocationBreaksTransactional()).isFalse();
    }

    @Test
    void selfInjectionViaProxyMakesTransactionalWork() {
        assertThat(proxyExposureService.selfInvocationViaProxyWorks()).isTrue();
    }

    @Test
    void transactionalOnPrivateMethodIsIgnored() {
        assertThat(proxyExposureService.privateTransactionalMethodDoesNotWork()).isFalse();
    }

    @Test
    void transactionalOnFinalMethodDoesNotWorkWithProxyOverrideModel() {
        assertThat(proxyExposureService.finalTransactionalMethodDoesNotWork()).isFalse();
    }
}
