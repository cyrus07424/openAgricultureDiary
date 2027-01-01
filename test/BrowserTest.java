import org.junit.Test;
import org.openqa.selenium.htmlunit.HtmlUnitDriver;
import play.Application;
import play.inject.guice.GuiceApplicationBuilder;
import play.test.TestBrowser;
import play.test.WithBrowser;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;

public class BrowserTest extends WithBrowser {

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

    @Override
    protected TestBrowser provideBrowser(int port) {
        // JavaScript is disabled: the bundled HtmlUnit engine cannot parse the
        // modern syntax used by the application's scripts, and this smoke test
        // only checks the server-rendered pages.
        return new TestBrowser(new HtmlUnitDriver(false), "http://localhost:" + port);
    }

    @Test
    public void testBrowser() {
        browser.goTo("http://localhost:" + port);

        // The root page redirects unauthenticated visitors to the login page.
        assertThat(browser.getDriver().getTitle(), org.hamcrest.CoreMatchers.startsWith("OpenAgricultureDiary"));
        assertThat(browser.$("input[name='email']").count(), equalTo(1));
        assertThat(browser.$("input[name='password']").count(), equalTo(1));
    }
}
