/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : PricingStrategyFactory.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Factory pattern: picks the pricing strategy for a task at
 *               runtime. Spring injects every PricingStrategy component, so
 *               a new modality only needs a new strategy class. Startup fails
 *               if a modality has no strategy.
 *  Design ref : TRD 7.9 (Strategy and Factory patterns)
 *  Traces to  : FR10, FR16
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.pricing;

import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.billing.domain.ImageModality;
import uk.ac.kingston.ims.billing.domain.TaskType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Chooses a {@link PricingStrategy} by task type and modality. */
@Component
public class PricingStrategyFactory {

    private final Map<ImageModality, PricingStrategy> strategiesByModality = new EnumMap<>(ImageModality.class);
    private final PricingStrategy baseTariffStrategy;

    /**
     * @param strategies every strategy component; exactly one has no modality
     * @throws IllegalStateException if a modality has no strategy, or two
     */
    public PricingStrategyFactory(List<PricingStrategy> strategies) {
        PricingStrategy withoutModality = null;
        for (PricingStrategy strategy : strategies) {
            if (strategy.modality() == null) {
                withoutModality = strategy;
            } else if (strategiesByModality.put(strategy.modality(), strategy) != null) {
                throw new IllegalStateException("Two pricing strategies for " + strategy.modality());
            }
        }
        for (ImageModality modality : ImageModality.values()) {
            if (!strategiesByModality.containsKey(modality)) {
                throw new IllegalStateException("No pricing strategy for " + modality);
            }
        }
        if (withoutModality == null) {
            throw new IllegalStateException("No pricing strategy for tasks without a modality");
        }
        this.baseTariffStrategy = withoutModality;
    }

    /**
     * @param taskType the task
     * @param modality its modality; null only for CONSULTATION
     * @return the strategy to price it with
     * @throws IllegalArgumentException an image task without a modality
     */
    public PricingStrategy select(TaskType taskType, ImageModality modality) {
        if (taskType == TaskType.CONSULTATION) {
            return baseTariffStrategy; // flat fee, whatever the modality (FR16)
        }
        if (modality == null) {
            throw new IllegalArgumentException(taskType + " needs a modality to be priced");
        }
        return strategiesByModality.get(modality);
    }
}
