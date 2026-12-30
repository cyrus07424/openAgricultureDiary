package controllers;

import actions.Authenticated;
import actions.AuthenticatedAction;
import actions.GlobalConfig;
import forms.AccountDeleteForm;
import models.User;
import play.data.Form;
import play.data.FormFactory;
import play.i18n.Messages;
import play.i18n.MessagesApi;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repositoryies.UserRepository;
import views.html.account.delete;

import javax.inject.Inject;
import java.util.Locale;
import java.util.concurrent.CompletionStage;

/**
 * Account deletion (issue #126): removes the current user together with
 * every record they own, after confirming by email address.
 */
@Authenticated
@GlobalConfig
public class AccountController extends Controller {

    private final UserRepository userRepository;
    private final FormFactory formFactory;
    private final MessagesApi messagesApi;

    @Inject
    public AccountController(UserRepository userRepository,
                             FormFactory formFactory,
                             MessagesApi messagesApi) {
        this.userRepository = userRepository;
        this.formFactory = formFactory;
        this.messagesApi = messagesApi;
    }

    private User getCurrentUser(Http.Request request) {
        return request.attrs().get(AuthenticatedAction.USER_KEY);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public Result showDelete(Http.Request request) {
        Form<AccountDeleteForm> deleteForm = formFactory.form(AccountDeleteForm.class);
        return ok(delete.render(deleteForm, request, messagesApi.preferred(request)));
    }

    public CompletionStage<Result> delete(Http.Request request) {
        User user = getCurrentUser(request);
        Messages messages = messagesApi.preferred(request);
        Form<AccountDeleteForm> deleteForm = formFactory.form(AccountDeleteForm.class).bindFromRequest(request);
        if (deleteForm.hasErrors()
                || !normalize(user.getEmail()).equals(normalize(deleteForm.get().getEmail()))) {
            Form<AccountDeleteForm> errorForm = deleteForm.withError("email", messages.at("account.delete.error.mismatch"));
            return java.util.concurrent.CompletableFuture.completedFuture(
                    badRequest(delete.render(errorForm, request, messages)));
        }
        return userRepository.deleteAccount(user.getId()).thenApply(v ->
                redirect(routes.AuthController.showLogin())
                        .removingFromSession(request, "userId")
                        .flashing("success", messages.at("account.delete.done")));
    }
}
