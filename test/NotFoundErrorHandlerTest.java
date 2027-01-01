import org.junit.Test;
import play.Application;
import play.inject.guice.GuiceApplicationBuilder;
import play.mvc.Result;
import play.test.WithApplication;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static play.test.Helpers.*;

public class NotFoundErrorHandlerTest extends WithApplication {

    @Override
    protected Application provideApplication() {
        return new GuiceApplicationBuilder()
            .configure("play.evolutions.db.default.enabled", "true")
            .configure("play.evolutions.db.default.autoApply", "true")
            .configure("play.filters.hosts.allowed", List.of("localhost", "localhost:19001"))
            .configure("db.default.driver", "org.h2.Driver")
            .configure("db.default.url", "jdbc:h2:mem:test;MODE=PostgreSQL")
            .build();
    }

    @Test
    public void unknownPathShowsFriendlyNotFoundPageInJapanese() {
        Result result = route(app, fakeRequest(GET, "/no-such-path-404-check")
            .header("Accept-Language", "ja"));
        assertThat(result.status()).isEqualTo(NOT_FOUND);
        assertThat(contentAsString(result)).contains("ページが見つかりません");
        assertThat(contentAsString(result)).doesNotContain("For request 'GET");
    }

    @Test
    public void unknownPathShowsFriendlyNotFoundPageInEnglish() {
        Result result = route(app, fakeRequest(GET, "/no-such-path-404-check")
            .header("Accept-Language", "en"));
        assertThat(result.status()).isEqualTo(NOT_FOUND);
        assertThat(contentAsString(result)).contains("Page not found");
    }
}
