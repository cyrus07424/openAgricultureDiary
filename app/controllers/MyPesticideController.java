package controllers;

import actions.Authenticated;
import actions.AuthenticatedAction;
import actions.GlobalConfig;
import jakarta.persistence.PersistenceException;
import models.MyPesticide;
import models.User;
import play.data.Form;
import play.data.FormFactory;
import play.i18n.MessagesApi;
import play.libs.concurrent.ClassLoaderExecutionContext;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Results;
import repositoryies.MyPesticideRepository;
import repositoryies.PesticideRepository;
import services.SlackNotificationService;
import utils.DilutionRange;
import views.html.myPesticide.createForm;
import views.html.myPesticide.editForm;
import views.html.myPesticide.list;

import javax.inject.Inject;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

@Authenticated
@GlobalConfig
public class MyPesticideController extends Controller {

    private final MyPesticideRepository myPesticideRepository;
    private final PesticideRepository pesticideRepository;
    private final FormFactory formFactory;
    private final ClassLoaderExecutionContext classLoaderExecutionContext;
    private final MessagesApi messagesApi;
    private final SlackNotificationService slackNotificationService;

    @Inject
    public MyPesticideController(FormFactory formFactory,
                                 MyPesticideRepository myPesticideRepository,
                                 PesticideRepository pesticideRepository,
                                 ClassLoaderExecutionContext classLoaderExecutionContext,
                                 MessagesApi messagesApi,
                                 SlackNotificationService slackNotificationService) {
        this.myPesticideRepository = myPesticideRepository;
        this.pesticideRepository = pesticideRepository;
        this.formFactory = formFactory;
        this.classLoaderExecutionContext = classLoaderExecutionContext;
        this.messagesApi = messagesApi;
        this.slackNotificationService = slackNotificationService;
    }

    private User getCurrentUser(Http.Request request) {
        return request.attrs().get(AuthenticatedAction.USER_KEY);
    }

    private Result GO_MY_PESTICIDE_LIST = Results.redirect(
            routes.MyPesticideController.list(0, "id", "asc", "")
    );

    /**
     * Display the paginated list of the user's own pesticide definitions.
     */
    public CompletionStage<Result> list(Http.Request request, int page, String sortBy, String order, String filter) {
        User user = getCurrentUser(request);
        return myPesticideRepository.pageByUser(page, 10, sortBy, order, filter, user.getId()).thenApplyAsync(pagedList -> {
            return ok(list.render(pagedList, sortBy, order, filter, request, messagesApi.preferred(request)));
        }, classLoaderExecutionContext.current());
    }

    /**
     * Display the 'new pesticide definition form'.
     */
    public CompletionStage<Result> create(Http.Request request) {
        Form<MyPesticide> myPesticideForm = formFactory.form(MyPesticide.class);
        return pesticideRepository.options().thenApplyAsync((Map<String, String> pesticides) -> {
            return ok(createForm.render(myPesticideForm, pesticides, request, messagesApi.preferred(request)));
        }, classLoaderExecutionContext.current());
    }

    /**
     * Handle the 'new pesticide definition form' submission
     */
    public CompletionStage<Result> save(Http.Request request) {
        User user = getCurrentUser(request);
        Form<MyPesticide> myPesticideForm = formFactory.form(MyPesticide.class).bindFromRequest(request);
        if (myPesticideForm.hasErrors()) {
            return pesticideRepository.options().thenApplyAsync(pesticides -> {
                return badRequest(createForm.render(myPesticideForm, pesticides, request, messagesApi.preferred(request)));
            }, classLoaderExecutionContext.current());
        }

        MyPesticide myPesticide = myPesticideForm.get();
        myPesticide.setUser(user); // Set the current user as the owner
        Long registrationId = myPesticide.getPesticideRegistration() != null
                ? myPesticide.getPesticideRegistration().getId() : null;
        if (registrationId == null) {
            return insertPesticide(request, myPesticide, user);
        }
        return pesticideRepository.findById(registrationId).thenComposeAsync(registration -> {
            if (registration.isPresent() && !DilutionRange.isWithinRegisteredRange(
                    registration.get().getDilutionAmount(), myPesticide.getDilution())) {
                Form<MyPesticide> errorForm = myPesticideForm.withError("dilution", "mypesticides.dilution.outofrange");
                return pesticideRepository.options().thenApplyAsync(pesticides -> {
                    return badRequest(createForm.render(errorForm, pesticides, request, messagesApi.preferred(request)));
                }, classLoaderExecutionContext.current());
            }
            return insertPesticide(request, myPesticide, user);
        }, classLoaderExecutionContext.current());
    }

    private CompletionStage<Result> insertPesticide(Http.Request request, MyPesticide myPesticide, User user) {
        return myPesticideRepository.insert(myPesticide).thenApplyAsync(data -> {
            slackNotificationService.notifyDataCreation("自分の農薬定義", myPesticide.getDisplayLabel(), user, request)
                .exceptionally(throwable -> {
                    play.Logger.of(MyPesticideController.class).warn("Failed to send Slack creation notification for my pesticide: " + myPesticide.getDisplayLabel(), throwable);
                    return false;
                });

            return GO_MY_PESTICIDE_LIST
                    .flashing("success", messagesApi.preferred(request).apply("flash.mypesticide.created"));
        }, classLoaderExecutionContext.current());
    }

    /**
     * Display the 'edit form' of an existing pesticide definition.
     */
    public CompletionStage<Result> edit(Http.Request request, Long id) {
        User user = getCurrentUser(request);

        CompletionStage<Map<String, String>> pesticidesFuture = pesticideRepository.options();

        return myPesticideRepository.lookupByUser(id, user.getId()).thenCombineAsync(pesticidesFuture, (myPesticideOptional, pesticides) -> {
            if (myPesticideOptional.isEmpty()) {
                return notFound("Pesticide definition not found or you don't have permission to access it");
            }
            MyPesticide p = myPesticideOptional.get();
            Form<MyPesticide> myPesticideForm = formFactory.form(MyPesticide.class).fill(p);
            return ok(editForm.render(id, myPesticideForm, pesticides, request, messagesApi.preferred(request)));
        }, classLoaderExecutionContext.current());
    }

    /**
     * Handle the 'edit form' submission
     */
    public CompletionStage<Result> update(Http.Request request, Long id) throws PersistenceException {
        User user = getCurrentUser(request);
        Form<MyPesticide> myPesticideForm = formFactory.form(MyPesticide.class).bindFromRequest(request);
        if (myPesticideForm.hasErrors()) {
            return pesticideRepository.options().thenApplyAsync(pesticides -> {
                return badRequest(editForm.render(id, myPesticideForm, pesticides, request, messagesApi.preferred(request)));
            }, classLoaderExecutionContext.current());
        } else {
            MyPesticide newData = myPesticideForm.get();
            newData.setUser(user); // Ensure the definition belongs to current user
            Long registrationId = newData.getPesticideRegistration() != null
                    ? newData.getPesticideRegistration().getId() : null;
            if (registrationId == null) {
                return updatePesticide(request, id, newData, user);
            }
            return pesticideRepository.findById(registrationId).thenComposeAsync(registration -> {
                if (registration.isPresent() && !DilutionRange.isWithinRegisteredRange(
                        registration.get().getDilutionAmount(), newData.getDilution())) {
                    Form<MyPesticide> errorForm = myPesticideForm.withError("dilution", "mypesticides.dilution.outofrange");
                    return pesticideRepository.options().thenApplyAsync(pesticides -> {
                        return badRequest(editForm.render(id, errorForm, pesticides, request, messagesApi.preferred(request)));
                    }, classLoaderExecutionContext.current());
                }
                return updatePesticide(request, id, newData, user);
            }, classLoaderExecutionContext.current());
        }
    }

    private CompletionStage<Result> updatePesticide(Http.Request request, Long id, MyPesticide newData, User user) {
        return myPesticideRepository.updateByUser(id, newData, user.getId()).thenApplyAsync(data -> {
                if (data.isEmpty()) {
                    return notFound("Pesticide definition not found or you don't have permission to update it");
                }

                slackNotificationService.notifyDataUpdate("自分の農薬定義", newData.getDisplayLabel(), user, request)
                    .exceptionally(throwable -> {
                        play.Logger.of(MyPesticideController.class).warn("Failed to send Slack update notification for my pesticide: " + id, throwable);
                        return false;
                    });

                return GO_MY_PESTICIDE_LIST
                        .flashing("success", messagesApi.preferred(request).apply("flash.mypesticide.updated"));
            }, classLoaderExecutionContext.current());
    }

    /**
     * Handle pesticide definition deletion
     */
    public CompletionStage<Result> delete(Http.Request request, Long id) {
        User user = getCurrentUser(request);
        return myPesticideRepository.lookupByUser(id, user.getId()).thenComposeAsync(myPesticideOptional -> {
            if (myPesticideOptional.isEmpty()) {
                return CompletableFuture.completedFuture(notFound("Pesticide definition not found or you don't have permission to delete it"));
            }

            MyPesticide myPesticide = myPesticideOptional.get();
            String label = myPesticide.getDisplayLabel();

            return myPesticideRepository.deleteByUser(id, user.getId()).thenApplyAsync(success -> {
                if (!success) {
                    return notFound("Pesticide definition not found or you don't have permission to delete it");
                }

                slackNotificationService.notifyDataDeletion("自分の農薬定義", label, user, request)
                    .exceptionally(throwable -> {
                        play.Logger.of(MyPesticideController.class).warn("Failed to send Slack deletion notification for my pesticide: " + label, throwable);
                        return false;
                    });

                return GO_MY_PESTICIDE_LIST
                        .flashing("success", messagesApi.preferred(request).apply("flash.mypesticide.deleted"));
            }, classLoaderExecutionContext.current());
        }, classLoaderExecutionContext.current());
    }
}
