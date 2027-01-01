import controllers.routes;
import models.User;
import org.junit.Test;
import play.Application;
import play.inject.guice.GuiceApplicationBuilder;
import play.mvc.Http;
import play.mvc.Result;
import play.test.WithApplication;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static play.api.test.CSRFTokenHelper.addCSRFToken;
import static play.test.Helpers.*;

public class FunctionalTest extends WithApplication {

    private static final String PASSWORD = "Preview-only-password-42!";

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

    private User createUser() {
        User user = new User("farmer", "farmer@example.test", PASSWORD);
        user.save();
        return user;
    }

    private Http.RequestBuilder authed(Http.RequestBuilder builder, User user) {
        return builder
            .header(HOST, "localhost:19001")
            .header("Accept-Language", "ja")
            .session("userId", user.getId().toString());
    }

    private Result createCrop(User user, String name) {
        return route(app, addCSRFToken(authed(fakeRequest(POST, routes.CropController.save().url()), user)
            .bodyForm(Map.of("name", name, "introduced", "2024-04-01"))));
    }

    @Test
    public void redirectHomePage() {
        Result result = route(app, fakeRequest(GET, routes.HomeController.index().url())
            .header(HOST, "localhost:19001"));

        assertThat(result.status()).isEqualTo(SEE_OTHER);
        assertThat(result.redirectLocation().get()).contains("/login");
    }

    @Test
    public void listCropsOnTheFirstPage() {
        User user = createUser();

        Result result = route(app, authed(fakeRequest(GET, routes.CropController.list(0, "name", "asc", "").url()), user));

        assertThat(result.status()).isEqualTo(OK);
        assertThat(contentAsString(result)).contains("作物管理 (0)");
    }

    @Test
    public void createANewCrop() {
        User user = createUser();

        Result result = createCrop(user, "TestCrop");
        assertThat(result.status()).isEqualTo(SEE_OTHER);
        assertThat(result.redirectLocation().get()).contains("/crops");

        Result list = route(app, authed(fakeRequest(GET, routes.CropController.list(0, "name", "asc", "").url()), user));
        assertThat(list.status()).isEqualTo(OK);
        assertThat(contentAsString(list)).contains("作物管理 (1)", "TestCrop");
    }

    @Test
    public void filterCropByName() {
        User user = createUser();
        assertThat(createCrop(user, "Apple").status()).isEqualTo(SEE_OTHER);
        assertThat(createCrop(user, "Banana").status()).isEqualTo(SEE_OTHER);

        Result result = route(app, authed(fakeRequest(GET, routes.CropController.list(0, "name", "asc", "Apple").url()), user));

        assertThat(result.status()).isEqualTo(OK);
        String body = contentAsString(result);
        assertThat(body).contains("作物管理 (1)", "Apple");
        assertThat(body).doesNotContain("Banana");
    }
}
