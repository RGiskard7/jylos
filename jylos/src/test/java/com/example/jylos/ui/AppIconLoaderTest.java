package com.example.jylos.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.example.jylos.tests.FxTestSupport;

import javafx.application.Platform;
import javafx.scene.image.ImageView;

/**
 * The icon shown in the startup splash and in About is drawn sharp on a Retina screen: it is
 * shown at its size in points but decoded with enough pixels for every point (two or more per
 * point), not decoded at that size and stretched.
 */
class AppIconLoaderTest {

    @Test
    void theIconViewHasMorePixelsThanPoints() throws Exception {
        Assumptions.assumeTrue(FxTestSupport.isFxRuntimeAvailable());
        AtomicReference<List<Double>> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                ImageView view = AppIconLoader.view(72).orElseThrow();
                result.set(List.of(view.getImage().getWidth(), view.getImage().getHeight(),
                        view.getLayoutBounds().getWidth(), view.getLayoutBounds().getHeight()));
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                done.countDown();
            }
        });
        assertTrue(done.await(30, TimeUnit.SECONDS), "never completed on the FX thread");
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
        List<Double> r = result.get();
        assertEquals(72.0, r.get(2), "shown width in points");
        assertEquals(72.0, r.get(3), "shown height in points");
        assertTrue(r.get(0) >= 144 && r.get(0) <= 1024, "decoded width: " + r.get(0));
        assertEquals(r.get(0), r.get(1), "decoded square");
    }
}
