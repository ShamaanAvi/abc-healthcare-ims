/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service (tests)
 *  File       : PricingStrategyTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Parameterized tests over the full tariff table (every task
 *               type x every modality) and the factory's runtime selection.
 *  Design ref : CWK1 Table 11, TRD 7.9, TRD 15
 *  Traces to  : FR10, FR16, C-8
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.pricing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import uk.ac.kingston.ims.billing.domain.ImageModality;
import uk.ac.kingston.ims.billing.domain.TaskType;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingStrategyTest {

    private final PricingStrategyFactory factory = new PricingStrategyFactory(
            List.of(new XRayPricing(), new CtPricing(), new MriPricing(), new BaseTariffPricing()));

    @ParameterizedTest(name = "{0} on {1} costs {2}")
    @CsvSource({
            "IMAGE_UPLOAD,        XRAY, 20.00",
            "IMAGE_REVIEW,        XRAY, 80.00",
            "REPORT_CONFIRMATION, XRAY, 40.00",
            "IMAGE_UPLOAD,        CT,   36.00",
            "IMAGE_REVIEW,        CT,   144.00",
            "REPORT_CONFIRMATION, CT,   72.00",
            "IMAGE_UPLOAD,        MRI,  50.00",
            "IMAGE_REVIEW,        MRI,  200.00",
            "REPORT_CONFIRMATION, MRI,  100.00"
    })
    void fullTariffTable(TaskType taskType, ImageModality modality, BigDecimal expected) {
        BigDecimal price = factory.select(taskType, modality).calculate(taskType);

        assertThat(price).isEqualTo(expected); // equals, so the scale (2 dp) is checked too
    }

    @ParameterizedTest
    @EnumSource(ImageModality.class)
    void consultationIsFlatFeeWhateverTheModality(ImageModality modality) {
        assertThat(factory.select(TaskType.CONSULTATION, modality).calculate(TaskType.CONSULTATION))
                .isEqualTo(new BigDecimal("60.00"));
        assertThat(factory.select(TaskType.CONSULTATION, null).calculate(TaskType.CONSULTATION))
                .isEqualTo(new BigDecimal("60.00"));
    }

    @Test
    void ctFlowCostsTwoHundredFiftyTwoPounds() {
        PricingStrategy ct = factory.select(TaskType.IMAGE_UPLOAD, ImageModality.CT);

        BigDecimal total = ct.calculate(TaskType.IMAGE_UPLOAD)
                .add(ct.calculate(TaskType.IMAGE_REVIEW))
                .add(ct.calculate(TaskType.REPORT_CONFIRMATION));

        assertThat(total).isEqualTo(new BigDecimal("252.00")); // the smoke-test figure
    }

    @Test
    void factorySelectsStrategyByModality() {
        assertThat(factory.select(TaskType.IMAGE_UPLOAD, ImageModality.XRAY)).isInstanceOf(XRayPricing.class);
        assertThat(factory.select(TaskType.IMAGE_UPLOAD, ImageModality.CT)).isInstanceOf(CtPricing.class);
        assertThat(factory.select(TaskType.IMAGE_UPLOAD, ImageModality.MRI)).isInstanceOf(MriPricing.class);
        assertThat(factory.select(TaskType.CONSULTATION, null)).isInstanceOf(BaseTariffPricing.class);
    }

    @Test
    void imageTaskWithoutModalityCannotBePriced() {
        assertThatThrownBy(() -> factory.select(TaskType.IMAGE_REVIEW, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void missingStrategyFailsAtStartup() {
        assertThatThrownBy(() -> new PricingStrategyFactory(List.of(new XRayPricing(), new BaseTariffPricing())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No pricing strategy for");
    }
}
