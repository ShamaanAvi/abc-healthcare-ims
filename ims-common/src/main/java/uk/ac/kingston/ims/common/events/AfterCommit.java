/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : AfterCommit.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Runs an action (publishing an event or audit record) only
 *               after the current database transaction commits, so events
 *               never describe rolled-back data. Outside a transaction the
 *               action runs immediately.
 *  Design ref : TRD 9, ADR-P4
 *  Traces to  : FR7, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.common.events;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Static helper around {@link TransactionSynchronizationManager}. */
public final class AfterCommit {

    private AfterCommit() {
        // static helper only
    }

    /**
     * @param action what to do once the surrounding transaction has committed;
     *               skipped if it rolls back
     */
    public static void run(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
