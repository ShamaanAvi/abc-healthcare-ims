/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : BackgroundCallRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : CallRunner on one daemon worker thread; results go back
 *               with Platform.runLater. Calls run in the order made.
 *  Design ref : TRD 13a
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import javafx.application.Platform;
import uk.ac.kingston.ims.desktop.api.GatewayException;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Default {@link CallRunner}: one background thread, callbacks on the FX thread. */
public class BackgroundCallRunner implements CallRunner {

    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "ims-desktop-api");
        thread.setDaemon(true); // never keeps the JVM alive after the window closes
        return thread;
    });

    @Override
    public <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<GatewayException> onFailure) {
        worker.submit(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (GatewayException failure) {
                Platform.runLater(() -> onFailure.accept(failure));
            } catch (Exception unexpected) {
                GatewayException wrapped = new GatewayException(-1,
                        "Unexpected error: " + unexpected.getClass().getSimpleName(), null);
                Platform.runLater(() -> onFailure.accept(wrapped));
            }
        });
    }
}
