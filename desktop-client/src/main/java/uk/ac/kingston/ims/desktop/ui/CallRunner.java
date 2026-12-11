/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : CallRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Runs a blocking API call away from the JavaFX application
 *               thread and hands the result or the failure back to it, so
 *               the window never freezes while waiting for the network.
 *  Design ref : TRD 13a
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import uk.ac.kingston.ims.desktop.api.GatewayException;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Runs gateway calls in the background. */
public interface CallRunner {

    /**
     * Runs {@code work} in the background, then calls exactly one of the
     * callbacks on the JavaFX application thread.
     *
     * @param work      the blocking call
     * @param onSuccess receives the result
     * @param onFailure receives the failure (any other exception is wrapped)
     * @param <T>       result type
     */
    <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<GatewayException> onFailure);
}
