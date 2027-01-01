import io.ebean.PagedList;
import models.Crop;
import org.junit.Test;
import play.Application;
import play.inject.guice.GuiceApplicationBuilder;
import play.test.WithApplication;
import repositoryies.CropRepository;

import java.text.SimpleDateFormat;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

public class ModelTest extends WithApplication {

    @Override
    protected Application provideApplication() {
        return new GuiceApplicationBuilder()
            .configure("play.evolutions.db.default.enabled", "true")
            .configure("play.evolutions.db.default.autoApply", "true")
            .configure("play.filters.hosts.allowed.0", "localhost:19001")
            .configure("db.default.driver", "org.h2.Driver")
            .configure("db.default.url", "jdbc:h2:mem:test;MODE=PostgreSQL")
            .build();
    }

    private String formatted(java.util.Date date) {
        return new SimpleDateFormat("yyyy-MM-dd").format(date);
    }

    private static final java.util.concurrent.atomic.AtomicLong IDS =
        new java.util.concurrent.atomic.AtomicLong(System.nanoTime() & 0xFFFFFF);

    private Long insertCrop(CropRepository repository, String name, String introduced) throws Exception {
        Crop crop = new Crop();
        // Ebean generates timestamp-based ids on H2, which collide when rows
        // are inserted within the same millisecond; assign explicit ids here.
        crop.setId(IDS.incrementAndGet());
        crop.setName(name);
        if (introduced != null) {
            crop.setIntroduced(new SimpleDateFormat("yyyy-MM-dd").parse(introduced));
        }
        return repository.insert(crop).toCompletableFuture().get();
    }

    @Test
    public void findById() throws Exception {
        final CropRepository cropRepository = app.injector().instanceOf(CropRepository.class);
        final Long id = insertCrop(cropRepository, "Macintosh", "1984-01-24");

        final Optional<Crop> found = cropRepository.lookup(id).toCompletableFuture().get();

        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Macintosh");
        assertThat(formatted(found.get().getIntroduced())).isEqualTo("1984-01-24");
    }

    @Test
    public void pagination() throws Exception {
        final CropRepository cropRepository = app.injector().instanceOf(CropRepository.class);
        insertCrop(cropRepository, "PgApple", null);
        insertCrop(cropRepository, "PgBanana", null);
        insertCrop(cropRepository, "PgCherry", null);

        final PagedList<Crop> firstPage = cropRepository.page(0, 2, "name", "ASC", "Pg").toCompletableFuture().get();
        assertThat(firstPage.getTotalCount()).isEqualTo(3);
        assertThat(firstPage.getList()).hasSize(2);
        assertThat(firstPage.getList().get(0).getName()).isEqualTo("PgApple");

        final PagedList<Crop> secondPage = cropRepository.page(1, 2, "name", "ASC", "Pg").toCompletableFuture().get();
        assertThat(secondPage.getTotalCount()).isEqualTo(3);
        assertThat(secondPage.getList()).hasSize(1);
        assertThat(secondPage.getList().get(0).getName()).isEqualTo("PgCherry");
    }
}
