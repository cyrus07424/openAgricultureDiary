import com.typesafe.config.Config;
import play.Environment;
import play.api.OptionalSourceMapper;
import play.api.routing.Router;
import play.http.DefaultHttpErrorHandler;
import play.i18n.Messages;
import play.i18n.MessagesApi;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Results;
import actions.GlobalConfigAction;
import utils.GoogleTagManager;
import utils.LegalLinksConfiguration;

import javax.inject.Inject;
import javax.inject.Provider;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Application error handler.
 *
 * Client errors with status 404 are rendered as a friendly page inside the
 * application layout instead of Play's raw built-in error page. Other errors
 * keep the default handling.
 */
public class ErrorHandler extends DefaultHttpErrorHandler {

    private final MessagesApi messagesApi;
    private final GoogleTagManager gtm;
    private final LegalLinksConfiguration legalLinks;

    @Inject
    public ErrorHandler(Config configuration, Environment environment,
                        OptionalSourceMapper sourceMapper, Provider<Router> routes,
                        MessagesApi messagesApi, GoogleTagManager gtm,
                        LegalLinksConfiguration legalLinks) {
        super(configuration, environment, sourceMapper, routes);
        this.messagesApi = messagesApi;
        this.gtm = gtm;
        this.legalLinks = legalLinks;
    }

    @Override
    public CompletionStage<Result> onClientError(Http.RequestHeader request, int statusCode, String message) {
        if (statusCode == Http.Status.NOT_FOUND) {
            Messages messages = messagesApi.preferred(request);
            Http.Request enhancedRequest = request.withBody(new Http.RequestBody(null))
                .addAttr(GlobalConfigAction.GTM_KEY, gtm != null ? gtm : new GoogleTagManager(null))
                .addAttr(GlobalConfigAction.LEGAL_LINKS_KEY, legalLinks != null ? legalLinks : new LegalLinksConfiguration(null));
            return CompletableFuture.completedFuture(
                Results.notFound(views.html.errors.notFound.render(enhancedRequest, messages))
            );
        }
        return super.onClientError(request, statusCode, message);
    }
}
