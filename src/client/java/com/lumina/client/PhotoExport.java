package com.lumina.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

final class PhotoExport {
    static void save(Minecraft client, SceneDirector scene, Consumer<String> message) {
        var target = client.gameRenderer.mainRenderTarget();
        var size = scene.crop(target.width, target.height);
        var directory = client.gameDirectory.toPath().resolve("screenshots");
        Screenshot.takeScreenshot(target, image -> CompletableFuture.supplyAsync(() -> write(image, directory, size))
                .thenAccept(result -> client.execute(() -> message.accept(result))));
    }

    private static String write(NativeImage image, Path directory, SceneDirector.Crop size) {
        try (image) {
            Files.createDirectories(directory);
            Path path = Files.createTempFile(directory, "Lumina-", ".png");
            try {
                if (image.getWidth() == size.width() && image.getHeight() == size.height()) {
                    image.writeToFile(path);
                } else try (var crop = new NativeImage(size.width(), size.height(), false)) {
                    int x = (image.getWidth()-size.width())/2;
                    int y = (image.getHeight()-size.height())/2;
                    image.copyRect(crop, x, y, 0, 0, size.width(), size.height(), false, false);
                    crop.writeToFile(path);
                }
            } catch (IOException | RuntimeException ex) {
                Files.deleteIfExists(path);
                throw ex;
            }
            return "Saved " + size.width() + " x " + size.height() + " PNG";
        } catch (IOException | RuntimeException ex) {
            return "Could not save photo";
        }
    }
}
