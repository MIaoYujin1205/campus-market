package com.campusmarket;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.web.MockMultipartFile;

import com.campusmarket.domain.ItemCondition;
import com.campusmarket.dto.AuthDtos.LoginRequest;
import com.campusmarket.dto.AuthDtos.RegisterRequest;
import com.campusmarket.dto.ItemDtos.ItemDetail;
import com.campusmarket.dto.ItemDtos.SaveItemRequest;
import com.campusmarket.service.AuthService;
import com.campusmarket.service.CategoryService;
import com.campusmarket.service.FileAssetService;
import com.campusmarket.service.ItemService;

// Run separately with -Dtest=DeployRecoveryIT. This exercises the deploy profile, not the test datasource.
class DeployRecoveryIT {

    private static final LoginRequest LOGIN = new LoginRequest("restore@demo.edu.cn", "Test@123456");
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");

    @Test
    void restartAndRestoreKeepTheMatchingDatabaseAndUploads(@TempDir Path root) throws Exception {
        Path volume = root.resolve("volume");
        Path backup = root.resolve("backup");
        Path restored = root.resolve("restored");
        ItemDetail original;
        try (var app = start(volume)) {
            var seller = app.getBean(AuthService.class)
                    .register(new RegisterRequest(LOGIN.email(), LOGIN.password(), "演练卖家"));
            var image = app.getBean(FileAssetService.class).upload(seller.id(),
                    new MockMultipartFile("file", "cover.png", "image/png", PNG));
            var category = app.getBean(CategoryService.class).listEnabled().getFirst();
            original = app.getBean(ItemService.class).create(seller.id(), new SaveItemRequest(
                    "备份时的教材", "仅供恢复演练", category.id(), 25, ItemCondition.GOOD, "图书馆", List.of(image.id())));
        }

        // Copy only after shutdown. The source can keep changing independently of the snapshot.
        copyVolume(volume, backup);
        try (var app = start(volume)) {
            verify(app, original);
            var updated = app.getBean(ItemService.class).update(original.seller().id(), original.id(),
                    new SaveItemRequest("备份后改名", original.description(), original.categoryId(), 30,
                            original.condition(), original.campusLocation(), List.of(original.images().getFirst().fileId())));
            assertEquals("备份后改名", updated.title());
        }

        copyVolume(backup, restored);
        try (var app = start(restored)) {
            verify(app, original);
        }
    }

    private ConfigurableApplicationContext start(Path volume) throws IOException {
        Files.createDirectories(volume);
        String directory = volume.toAbsolutePath().toString().replace('\\', '/');
        return new SpringApplicationBuilder(CampusMarketApplication.class)
                .registerShutdownHook(false)
                .initializers(context -> {
                    // Refuse any external datasource or upload overrides before creating beans.
                    var env = context.getEnvironment();
                    assertTrue(env.getRequiredProperty("spring.datasource.url")
                            .startsWith("jdbc:h2:file:" + directory + "/campusmarket;"));
                    assertEquals(directory + "/uploads", env.getRequiredProperty("app.storage.upload-dir"));
                })
                .run("--spring.profiles.active=deploy", "--server.address=127.0.0.1", "--server.port=0",
                        "--APP_DATA_DIR=" + directory, "--APP_UPLOAD_DIR=" + directory + "/uploads",
                        "--app.seed-demo-data=false", "--spring.main.banner-mode=off");
    }

    private void copyVolume(Path source, Path destination) throws IOException {
        assertTrue(Files.size(source.resolve("campusmarket.mv.db")) > 0);
        try (var paths = Files.walk(source)) {
            for (Path path : paths.toList()) {
                Files.copy(path, destination.resolve(source.relativize(path)));
            }
        }
    }

    private void verify(ConfigurableApplicationContext app, ItemDetail expected) throws Exception {
        var seller = app.getBean(AuthService.class).login(LOGIN).user();
        assertEquals(expected.seller().id(), seller.id());
        var item = app.getBean(ItemService.class).getDetail(expected.id(), seller.id(), false);
        assertEquals(expected.title(), item.title());
        assertEquals(expected.pricePoints(), item.pricePoints());
        assertEquals(expected.status(), item.status());
        assertEquals(expected.images(), item.images());

        String port = app.getEnvironment().getRequiredProperty("local.server.port");
        URI url = URI.create("http://127.0.0.1:" + port + item.images().getFirst().url());
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(10)).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, response.statusCode());
            assertArrayEquals(PNG, response.body());
        }
    }
}
