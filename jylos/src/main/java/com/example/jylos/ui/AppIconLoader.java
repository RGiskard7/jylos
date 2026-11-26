package com.example.jylos.ui;

import java.io.InputStream;
import java.util.Optional;

import com.example.jylos.AppConfig;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Screen;

/**
 * Loads the application window icon from {@link AppConfig#getWindowIconPath()}.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 1.0.0
 */
public final class AppIconLoader {

    private AppIconLoader() {
    }

    /**
     * Loads the natural-size icon for stages and dialog chrome.
     *
     * @return application icon when the resource exists
     */
    public static Optional<Image> load() {
        return load(0);
    }

    /**
     * The icon shown at {@code points} wide and high, sharp on any screen: decoded with as many
     * pixels per point as the sharpest screen has, and never fewer than two (a window can move
     * to a Retina screen after it opens). Decoding it at its size in points and letting the
     * screen stretch it, as {@link #load(double)} does, blurs it on a Retina screen.
     *
     * @param points width and height to show it at
     * @return the icon's view when the resource exists
     */
    public static Optional<ImageView> view(double points) {
        double scale = 2;
        for (Screen screen : Screen.getScreens()) {
            scale = Math.max(scale, screen.getOutputScaleX());
        }
        return load(Math.ceil(points * Math.min(scale, 4))).map(image -> {
            ImageView view = new ImageView(image);
            view.setFitWidth(points);
            view.setFitHeight(points);
            view.setPreserveRatio(true);
            view.setSmooth(true);
            return view;
        });
    }

    /**
     * Loads the application icon, optionally scaled for compact UI use.
     *
     * @param displaySize max width and height in pixels; {@code 0} keeps natural size
     * @return application icon when the resource exists
     */
    public static Optional<Image> load(double displaySize) {
        String path = AppConfig.getWindowIconPath();
        try (InputStream in = AppIconLoader.class.getResourceAsStream("/" + path)) {
            if (in == null) {
                return Optional.empty();
            }
            if (displaySize > 0) {
                return Optional.of(new Image(in, displaySize, displaySize, true, true));
            }
            return Optional.of(new Image(in));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
