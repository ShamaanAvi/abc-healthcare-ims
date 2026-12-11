/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : SameThreadCallRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : CallRunner for the UI tests: runs the call and its callback
 *               at once on the calling (JavaFX) thread, so each click's
 *               result is on screen before the test looks.
 *  Design ref : TRD 13a
 *  Traces to  : FR14
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import uk.ac.kingston.ims.desktop.api.GatewayException;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Synchronous {@link CallRunner}; fine with the instant {@link FakeGateway}. */
class SameThreadCallRunner implements CallRunner {

    @Override
    public <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<GatewayException> onFailure) {
        T result;
        try {
            result = work.call();
        } catch (GatewayException failure) {
            onFailure.accept(failure);
            return;
        } catch (Exception unexpected) {
            onFailure.accept(new GatewayException(-1, unexpected.toString(), null));
            return;
        }
        onSuccess.accept(result);
    }
}
