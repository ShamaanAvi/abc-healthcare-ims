/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : DemoDefaultsGuardTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Tests the demo-defaults policy: placeholder secrets, the
 *               RabbitMQ guest account and the seed are reported by name;
 *               the local environment only warns; any other environment
 *               refuses to start; real values pass; values never appear in
 *               the error message. Also checks the auto-configuration.
 *  Design ref : TRD Section 14, Remediation R04
 *  Traces to  : NFR1, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DemoDefaultsGuardTest {

    private static final String DEMO_JWT_SECRET = "change-me-to-a-random-secret-of-at-least-32-bytes";
    private static final String REAL_JWT_SECRET = "f3Qk9tYx2LmB7vRz4NcW8pHs1JdG6uEa0oKi5yTn";

    private static MockEnvironment demoConfiguration() {
        return new MockEnvironment()
                .withProperty("ims.jwt.secret", DEMO_JWT_SECRET)
                .withProperty("spring.datasource.password", "change-me-auth-db-password")
                .withProperty("spring.rabbitmq.username", "guest")
                .withProperty("spring.rabbitmq.password", "guest")
                .withProperty("ims.seed.enabled", "true");
    }

    private static MockEnvironment realConfiguration() {
        return new MockEnvironment()
                .withProperty("ims.jwt.secret", REAL_JWT_SECRET)
                .withProperty("spring.datasource.password", "Xk2!pq8Lw0zR")
                .withProperty("spring.rabbitmq.username", "ims-billing")
                .withProperty("spring.rabbitmq.password", "Rb7#Tq2mVn4s")
                .withProperty("ims.seed.enabled", "false");
    }

    @Test
    void demoConfiguration_reportsEverySettingByName() {
        assertThat(new DemoDefaultsGuard(demoConfiguration()).demoSettings()).containsExactly(
                "ims.jwt.secret", "spring.datasource.password", "spring.rabbitmq.password",
                "spring.rabbitmq.username", "ims.seed.enabled (demo accounts with published passwords)");
    }

    @Test
    void localEnvironment_isTheDefault_andOnlyWarns() {
        DemoDefaultsGuard guard = new DemoDefaultsGuard(demoConfiguration());

        assertThat(guard.environmentName()).isEqualTo(DemoDefaultsGuard.LOCAL);
        assertThatCode(guard::enforce).doesNotThrowAnyException();
    }

    @Test
    void otherEnvironment_refusesDemoSettings_withoutPrintingValues() {
        MockEnvironment configuration = demoConfiguration().withProperty("ims.environment", "Staging");

        assertThatThrownBy(new DemoDefaultsGuard(configuration)::enforce)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("staging")
                .hasMessageContaining("ims.jwt.secret")
                .hasMessageNotContaining(DEMO_JWT_SECRET)
                .hasMessageNotContaining("change-me-auth-db-password");
    }

    @Test
    void otherEnvironment_refusesTheSeedAlone() {
        MockEnvironment configuration = realConfiguration()
                .withProperty("ims.environment", "production")
                .withProperty("ims.seed.enabled", "true");

        assertThatThrownBy(new DemoDefaultsGuard(configuration)::enforce)
                .hasMessageContaining("ims.seed.enabled");
    }

    @Test
    void otherEnvironment_acceptsRealValues() {
        MockEnvironment configuration = realConfiguration().withProperty("ims.environment", "production");

        assertThat(new DemoDefaultsGuard(configuration).demoSettings()).isEmpty();
        assertThatCode(new DemoDefaultsGuard(configuration)::enforce).doesNotThrowAnyException();
    }

    @Test
    void blankOrMissingSecrets_areLeftToTheComponentThatNeedsThem() {
        assertThat(DemoDefaultsGuard.isDemoSecret(null)).isFalse();
        assertThat(DemoDefaultsGuard.isDemoSecret(" ")).isFalse();
        assertThat(DemoDefaultsGuard.isDemoSecret(" Change-Me-anything ")).isTrue();
        assertThat(DemoDefaultsGuard.isDemoSecret("GUEST")).isTrue();
    }

    @Test
    void autoConfiguration_stopsTheContextOutsideLocal() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ImsDeploymentAutoConfiguration.class))
                .withPropertyValues("ims.jwt.secret=" + DEMO_JWT_SECRET);

        runner.run(context -> assertThat(context).hasSingleBean(DemoDefaultsGuard.class));
        runner.withPropertyValues("ims.environment=production")
                .run(context -> assertThat(context).hasFailed());
    }
}
