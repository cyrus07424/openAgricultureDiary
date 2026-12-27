package controllers;

import actions.Authenticated;
import actions.AuthenticatedAction;
import actions.GlobalConfig;
import jakarta.persistence.PersistenceException;
import models.WorkHistory;
import models.User;
import models.Field;
import models.Crop;
import play.data.Form;
import play.data.FormFactory;
import play.i18n.MessagesApi;
import play.libs.concurrent.ClassLoaderExecutionContext;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import play.mvc.Results;
import repositoryies.WorkHistoryRepository;
import repositoryies.FieldRepository;
import repositoryies.CropRepository;
import repositoryies.MyPesticideRepository;
import services.SlackNotificationService;
import utils.GlobalConfigHelper;
import views.html.workHistory.createForm;
import views.html.workHistory.editForm;
import views.html.workHistory.list;
import views.html.workHistory.usageSummary;

import javax.inject.Inject;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.Map;

@Authenticated
@GlobalConfig
public class WorkHistoryController extends Controller {

    private final WorkHistoryRepository workHistoryRepository;
    private final FieldRepository fieldRepository;
    private final CropRepository cropRepository;
    private final MyPesticideRepository myPesticideRepository;
    private final FormFactory formFactory;
    private final ClassLoaderExecutionContext classLoaderExecutionContext;
    private final MessagesApi messagesApi;
    private final SlackNotificationService slackNotificationService;

    @Inject
    public WorkHistoryController(FormFactory formFactory,
                                WorkHistoryRepository workHistoryRepository,
                                FieldRepository fieldRepository,
                                CropRepository cropRepository,
                                MyPesticideRepository myPesticideRepository,
                                ClassLoaderExecutionContext classLoaderExecutionContext,
                                MessagesApi messagesApi,
                                SlackNotificationService slackNotificationService) {
        this.workHistoryRepository = workHistoryRepository;
        this.fieldRepository = fieldRepository;
        this.cropRepository = cropRepository;
        this.myPesticideRepository = myPesticideRepository;
        this.formFactory = formFactory;
        this.classLoaderExecutionContext = classLoaderExecutionContext;
        this.messagesApi = messagesApi;
        this.slackNotificationService = slackNotificationService;
    }

    private User getCurrentUser(Http.Request request) {
        return request.attrs().get(AuthenticatedAction.USER_KEY);
    }

    /**
     * Normalize the pesticide definition bound from the form: an empty
     * selection becomes null, and a definition that does not belong to
     * the current user is dropped instead of being linked.
     */
    private CompletionStage<WorkHistory> resolvePesticide(WorkHistory workHistory, User user) {
        if (workHistory.getPesticide() == null || workHistory.getPesticide().getId() == null) {
            workHistory.setPesticide(null);
            return CompletableFuture.completedFuture(workHistory);
        }
        Long pesticideId = workHistory.getPesticide().getId();
        return myPesticideRepository.lookupByUser(pesticideId, user.getId()).thenApply(optional -> {
            workHistory.setPesticide(optional.orElse(null));
            return workHistory;
        });
    }

    /**
     * This result directly redirect to work history list.
     */
    private Result GO_WORK_HISTORY_LIST = Results.redirect(
            routes.WorkHistoryController.list(0, "date", "desc", "")
    );

    /**
     * Display the paginated list of work history.
     *
     * @param page   Current page number (starts from 0)
     * @param sortBy Column to be sorted
     * @param order  Sort order (either asc or desc)
     * @param filter Filter applied on work history content
     */
    public CompletionStage<Result> list(Http.Request request, int page, String sortBy, String order, String filter) {
        User user = getCurrentUser(request);
        // Run a db operation in another thread (using DatabaseExecutionContext)
        return workHistoryRepository.pageByUser(page, 10, sortBy, order, filter, user.getId()).thenApplyAsync(pagedList -> {
            // This is the HTTP rendering thread context
            return ok(list.render(pagedList, sortBy, order, filter, request, messagesApi.preferred(request)));
        }, classLoaderExecutionContext.current());
    }

    /**
     * Download the work history as CSV, using the same sort order and
     * filter as the list view. The file is UTF-8 with a BOM so that
     * spreadsheet applications open it correctly.
     */
    public CompletionStage<Result> exportCsv(Http.Request request, String sortBy, String order, String filter) {
        User user = getCurrentUser(request);
        play.i18n.Messages messages = messagesApi.preferred(request);
        return workHistoryRepository.listByUser(sortBy, order, filter, user.getId()).thenApplyAsync(entries -> {
            StringBuilder csv = new StringBuilder();
            csv.append('\uFEFF');
            csv.append(String.join(",",
                    utils.CsvUtils.escape(messages.apply("workhistory.date")),
                    utils.CsvUtils.escape(messages.apply("workhistory.start.time")),
                    utils.CsvUtils.escape(messages.apply("workhistory.end.time")),
                    utils.CsvUtils.escape(messages.apply("workhistory.field")),
                    utils.CsvUtils.escape(messages.apply("workhistory.crop")),
                    utils.CsvUtils.escape(messages.apply("workhistory.description"))));
            csv.append("\r\n");
            for (WorkHistory entry : entries) {
                csv.append(String.join(",",
                        utils.CsvUtils.escape(entry.getDate() == null ? "" : entry.getDate().toString()),
                        utils.CsvUtils.escape(entry.getStartTime() == null ? "" : entry.getStartTime().toString()),
                        utils.CsvUtils.escape(entry.getEndTime() == null ? "" : entry.getEndTime().toString()),
                        utils.CsvUtils.escape(entry.getField() == null ? "" : entry.getField().getName()),
                        utils.CsvUtils.escape(entry.getCrop() == null ? "" : entry.getCrop().getName()),
                        utils.CsvUtils.escape(entry.getContent())));
                csv.append("\r\n");
            }
            return ok(csv.toString())
                    .as("text/csv; charset=UTF-8")
                    .withHeader("Content-Disposition", "attachment; filename=\"work-history.csv\"");
        }, classLoaderExecutionContext.current());
    }

    /**
     * Display the 'edit form' of a existing WorkHistory.
     *
     * @param id Id of the work history to edit
     */
    public CompletionStage<Result> edit(Http.Request request, Long id) {
        User user = getCurrentUser(request);

        // Run the lookup in another thread:
        return workHistoryRepository.lookupByUser(id, user.getId()).thenApplyAsync(workHistoryOptional -> {
            if (workHistoryOptional.isEmpty()) {
                return notFound("WorkHistory not found or you don't have permission to access it");
            }
            // This is the HTTP rendering thread context
            WorkHistory wh = workHistoryOptional.get();
            Form<WorkHistory> workHistoryForm = formFactory.form(WorkHistory.class).fill(wh);
            
            // Get the options and render the form synchronously in this thread
            try {
                Map<String, String> fields = fieldRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                Map<String, String> crops = cropRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                Map<String, String> pesticides = myPesticideRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                return ok(editForm.render(id, workHistoryForm, fields, crops, pesticides, request, messagesApi.preferred(request)));
            } catch (Exception e) {
                return internalServerError("Error loading form data");
            }
        }, classLoaderExecutionContext.current());
    }

    /**
     * Handle the 'edit form' submission
     *
     * @param id Id of the work history to edit
     */
    public CompletionStage<Result> update(Http.Request request, Long id) throws PersistenceException {
        User user = getCurrentUser(request);
        Form<WorkHistory> workHistoryForm = formFactory.form(WorkHistory.class).bindFromRequest(request);
        if (workHistoryForm.hasErrors()) {
            // This is the HTTP rendering thread context
            try {
                Map<String, String> fields = fieldRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                Map<String, String> crops = cropRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                Map<String, String> pesticides = myPesticideRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                return java.util.concurrent.CompletableFuture.completedFuture(
                    badRequest(editForm.render(id, workHistoryForm, fields, crops, pesticides, request, messagesApi.preferred(request)))
                );
            } catch (Exception e) {
                return java.util.concurrent.CompletableFuture.completedFuture(internalServerError("Error loading form data"));
            }
        } else {
            WorkHistory newWorkHistoryData = workHistoryForm.get();
            newWorkHistoryData.setUser(user); // Ensure the work history belongs to current user
            // Run update operation, then re-adjust the pesticide stock:
            // return the previous definition's estimated amount and
            // deduct the updated definition's estimated amount, so an
            // edit keeps the recorded stock in step with the entry.
            return workHistoryRepository.lookupByUser(id, user.getId()).thenComposeAsync(oldOptional -> {
                Long oldPesticideId = oldOptional
                        .map(old -> old.getPesticide() != null ? old.getPesticide().getId() : null)
                        .orElse(null);
                return resolvePesticide(newWorkHistoryData, user).thenComposeAsync(resolved ->
                    workHistoryRepository.updateByUser(id, resolved, user.getId()).thenComposeAsync(data -> {
                        if (data.isEmpty()) {
                            return CompletableFuture.completedFuture(data);
                        }
                        CompletionStage<Boolean> restored = oldPesticideId == null
                                ? CompletableFuture.completedFuture(false)
                                : myPesticideRepository.restoreStockForApplication(oldPesticideId, user.getId());
                        return restored.thenCompose(ignored -> {
                            if (resolved.getPesticide() == null) {
                                return CompletableFuture.completedFuture(data);
                            }
                            return myPesticideRepository
                                    .deductStockForApplication(resolved.getPesticide().getId(), user.getId())
                                    .thenApply(deducted -> data);
                        });
                    }), classLoaderExecutionContext.current());
            }, classLoaderExecutionContext.current()).thenApplyAsync(data -> {
                if (data.isEmpty()) {
                    return notFound("WorkHistory not found or you don't have permission to update it");
                }
                
                // Send Slack notification for work history update  
                slackNotificationService.notifyDataUpdate("作業履歴", "ID:" + id, user, request)
                    .exceptionally(throwable -> {
                        play.Logger.of(WorkHistoryController.class).warn("Failed to send Slack update notification for work history: " + id, throwable);
                        return false;
                    });
                
                // This is the HTTP rendering thread context
                return GO_WORK_HISTORY_LIST
                        .flashing("success", "Work history has been updated");
            }, classLoaderExecutionContext.current());
        }
    }

    /**
     * Display the 'new work history form'.
     */
    public CompletionStage<Result> create(Http.Request request) {
        User user = getCurrentUser(request);
        Form<WorkHistory> workHistoryForm = formFactory.form(WorkHistory.class);
        
        // Get options for fields, crops and pesticide definitions
        return fieldRepository.optionsByUser(user.getId()).thenCombineAsync(
            cropRepository.optionsByUser(user.getId()),
            (fields, crops) -> {
                // This is the HTTP rendering thread context
                try {
                    Map<String, String> pesticides = myPesticideRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                    return ok(createForm.render(workHistoryForm, fields, crops, pesticides, request, messagesApi.preferred(request)));
                } catch (Exception e) {
                    return internalServerError("Error loading form data");
                }
            },
            classLoaderExecutionContext.current()
        );
    }

    /**
     * Display the 'new work history form' pre-filled with the values of an
     * existing entry, so a similar entry can be recorded with less typing.
     * Saving the form creates a new entry; the original is not modified.
     *
     * @param id Id of the work history to copy
     */
    public CompletionStage<Result> copy(Http.Request request, Long id) {
        User user = getCurrentUser(request);

        return workHistoryRepository.lookupByUser(id, user.getId()).thenApplyAsync(workHistoryOptional -> {
            if (workHistoryOptional.isEmpty()) {
                return notFound("WorkHistory not found or you don't have permission to access it");
            }
            WorkHistory source = workHistoryOptional.get();
            Form<WorkHistory> workHistoryForm = formFactory.form(WorkHistory.class).fill(source);

            try {
                Map<String, String> fields = fieldRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                Map<String, String> crops = cropRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                Map<String, String> pesticides = myPesticideRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                return ok(createForm.render(workHistoryForm, fields, crops, pesticides, request, messagesApi.preferred(request)));
            } catch (Exception e) {
                return internalServerError("Error loading form data");
            }
        }, classLoaderExecutionContext.current());
    }

    /**
     * Handle the 'new work history form' submission
     */
    public CompletionStage<Result> save(Http.Request request) {
        User user = getCurrentUser(request);
        Form<WorkHistory> workHistoryForm = formFactory.form(WorkHistory.class).bindFromRequest(request);
        if (workHistoryForm.hasErrors()) {
            // This is the HTTP rendering thread context
            try {
                Map<String, String> fields = fieldRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                Map<String, String> crops = cropRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                Map<String, String> pesticides = myPesticideRepository.optionsByUser(user.getId()).toCompletableFuture().get();
                return java.util.concurrent.CompletableFuture.completedFuture(
                    badRequest(createForm.render(workHistoryForm, fields, crops, pesticides, request, messagesApi.preferred(request)))
                );
            } catch (Exception e) {
                return java.util.concurrent.CompletableFuture.completedFuture(internalServerError("Error loading form data"));
            }
        }

        WorkHistory workHistory = workHistoryForm.get();
        workHistory.setUser(user); // Set the current user as the owner
        // The "Save and add another" button submits continue=true: after saving,
        // reopen the new-entry form pre-filled with the saved values (via the
        // copy action) so similar entries can be recorded with less retyping.
        boolean continueInput = request.body().asFormUrlEncoded() != null
                && request.body().asFormUrlEncoded().containsKey("continue");
        // Run insert db operation, then deduct the estimated amount
        // from the linked pesticide definition's stock, then redirect
        // (edits and deletions re-adjust the stock in their handlers)
        return resolvePesticide(workHistory, user).thenComposeAsync(resolved ->
            workHistoryRepository.insert(resolved).thenCompose(newId -> {
                if (resolved.getPesticide() == null) {
                    return java.util.concurrent.CompletableFuture.completedFuture(newId);
                }
                return myPesticideRepository
                        .deductStockForApplication(resolved.getPesticide().getId(), user.getId())
                        .thenApply(deducted -> newId);
            }), classLoaderExecutionContext.current()).thenApplyAsync(data -> {
            // Send Slack notification for work history creation
            slackNotificationService.notifyDataCreation("作業履歴", workHistory.getContent(), user, request)
                .exceptionally(throwable -> {
                    play.Logger.of(WorkHistoryController.class).warn("Failed to send Slack creation notification for work history: " + workHistory.getContent(), throwable);
                    return false;
                });
            
            // This is the HTTP rendering thread context
            String createdMessage = messagesApi.preferred(request).apply("flash.workhistory.created");
            if (continueInput) {
                return Results.redirect(routes.WorkHistoryController.copy(data))
                        .flashing("success", createdMessage);
            }
            return GO_WORK_HISTORY_LIST
                    .flashing("success", createdMessage);
        }, classLoaderExecutionContext.current());
    }

    /**
     * Handle work history deletion
     */
    public CompletionStage<Result> delete(Http.Request request, Long id) {
        User user = getCurrentUser(request);
        // First lookup the work history to get its content for notification
        return workHistoryRepository.lookupByUser(id, user.getId()).thenComposeAsync(workHistoryOptional -> {
            if (workHistoryOptional.isEmpty()) {
                return CompletableFuture.completedFuture(notFound("Work history not found or you don't have permission to delete it"));
            }
            
            WorkHistory workHistory = workHistoryOptional.get();
            String workHistoryContent = workHistory.getContent();
            Long linkedPesticideId = workHistory.getPesticide() != null
                    ? workHistory.getPesticide().getId() : null;

            // Run delete db operation, then return the estimated amount
            // that was deducted for this entry to the definition's
            // stock, then redirect
            return workHistoryRepository.deleteByUser(id, user.getId()).thenComposeAsync(success -> {
                if (!success || linkedPesticideId == null) {
                    return CompletableFuture.completedFuture(success);
                }
                return myPesticideRepository
                        .restoreStockForApplication(linkedPesticideId, user.getId())
                        .thenApply(restored -> success);
            }, classLoaderExecutionContext.current()).thenApplyAsync(success -> {
                if (!success) {
                    return notFound("Work history not found or you don't have permission to delete it");
                }
                
                // Send Slack notification for work history deletion
                slackNotificationService.notifyDataDeletion("作業履歴", workHistoryContent, user, request)
                    .exceptionally(throwable -> {
                        play.Logger.of(WorkHistoryController.class).warn("Failed to send Slack deletion notification for work history: " + workHistoryContent, throwable);
                        return false;
                    });
                
                // This is the HTTP rendering thread context
                return GO_WORK_HISTORY_LIST
                        .flashing("success", "Work history has been deleted");
            }, classLoaderExecutionContext.current());
        }, classLoaderExecutionContext.current());
    }

    /**
     * Display the yearly pesticide usage summary: application counts
     * grouped by pesticide definition, by field and by crop.
     *
     * @param year Calendar year to summarize; 0 means the current year
     */
    public CompletionStage<Result> usageSummary(Http.Request request, int year) {
        User user = getCurrentUser(request);
        int targetYear = year == 0 ? java.time.LocalDate.now().getYear() : year;
        return workHistoryRepository.pesticideApplicationsByUser(user.getId(), targetYear).thenCombineAsync(
            workHistoryRepository.pesticideApplicationYears(user.getId()),
            (entries, years) -> {
                java.util.Map<String, Long> byField = new java.util.LinkedHashMap<>();
                java.util.Map<String, Long> byCrop = new java.util.LinkedHashMap<>();
                // Group by definition, not by display label: two definitions can
                // share a label while pointing at different registrations
                // (different crops) with different application limits.
                java.util.Map<Long, models.MyPesticide> pesticideById = new java.util.LinkedHashMap<>();
                java.util.Map<Long, Long> countById = new java.util.LinkedHashMap<>();
                java.util.Map<Long, java.time.LocalDate> lastDateById = new java.util.LinkedHashMap<>();
                for (WorkHistory entry : entries) {
                    if (entry.getPesticide() != null) {
                        Long definitionId = entry.getPesticide().getId();
                        pesticideById.putIfAbsent(definitionId, entry.getPesticide());
                        countById.merge(definitionId, 1L, Long::sum);
                        if (entry.getDate() != null) {
                            lastDateById.merge(definitionId, entry.getDate(),
                                    (a, b) -> a.isAfter(b) ? a : b);
                        }
                    }
                    if (entry.getField() != null) {
                        byField.merge(entry.getField().getName(), 1L, Long::sum);
                    }
                    if (entry.getCrop() != null) {
                        byCrop.merge(entry.getCrop().getName(), 1L, Long::sum);
                    }
                }
                java.util.List<models.PesticideUsageSummaryRow> byPesticide = new java.util.ArrayList<>();
                for (java.util.Map.Entry<Long, Long> row : countById.entrySet()) {
                    models.MyPesticide definition = pesticideById.get(row.getKey());
                    models.PesticideRegistration registration =
                            definition != null ? definition.getPesticideRegistration() : null;
                    String limitText = registration != null ? registration.getMainAgentUsageCount() : null;
                    java.util.OptionalInt limit = utils.UsageLimit.parse(limitText);
                    String label = definition != null ? definition.getDisplayLabel() : "";
                    // The registered limit applies per crop, so name the crop
                    // alongside the definition to keep rows distinguishable.
                    if (registration != null && registration.getCropName() != null
                            && !registration.getCropName().isEmpty()) {
                        label = label + " / " + registration.getCropName();
                    }
                    String usageTimeText = registration != null ? registration.getUsageTime() : null;
                    java.util.OptionalInt interval = utils.PreHarvestInterval.parseDays(usageTimeText);
                    java.time.LocalDate lastDate = lastDateById.get(row.getKey());
                    java.time.LocalDate earliestHarvest = interval.isPresent() && lastDate != null
                            ? lastDate.plusDays(interval.getAsInt()) : null;
                    byPesticide.add(new models.PesticideUsageSummaryRow(
                            label, row.getValue(), limitText,
                            limit.isPresent() ? limit.getAsInt() : null,
                            usageTimeText, lastDate, earliestHarvest));
                }
                if (!years.contains(targetYear)) {
                    years.add(0, targetYear);
                }
                return ok(usageSummary.render(targetYear, years, entries.size(), byPesticide, byField, byCrop, request, messagesApi.preferred(request)));
            },
            classLoaderExecutionContext.current()
        );
    }

    /**
     * Download the pesticide application records of one year as CSV
     * (date, field, crop, pesticide, registration number, dilution,
     * spray volume, work content, recorded by). The file is UTF-8
     * with a BOM so that spreadsheet applications open it correctly.
     *
     * @param year Calendar year to export; 0 means the current year
     */
    public CompletionStage<Result> exportApplicationsCsv(Http.Request request, int year) {
        User user = getCurrentUser(request);
        int targetYear = year == 0 ? java.time.LocalDate.now().getYear() : year;
        play.i18n.Messages messages = messagesApi.preferred(request);
        return workHistoryRepository.pesticideApplicationsByUser(user.getId(), targetYear).thenApplyAsync(entries -> {
            StringBuilder csv = new StringBuilder();
            csv.append('\uFEFF');
            csv.append(String.join(",",
                    utils.CsvUtils.escape(messages.apply("workhistory.date")),
                    utils.CsvUtils.escape(messages.apply("workhistory.field")),
                    utils.CsvUtils.escape(messages.apply("workhistory.crop")),
                    utils.CsvUtils.escape(messages.apply("mypesticides.pesticide")),
                    utils.CsvUtils.escape(messages.apply("mypesticides.registration.number")),
                    utils.CsvUtils.escape(messages.apply("mypesticides.dilution")),
                    utils.CsvUtils.escape(messages.apply("mypesticides.spray.volume")),
                    utils.CsvUtils.escape(messages.apply("workhistory.description")),
                    utils.CsvUtils.escape(messages.apply("pesticideusage.applicant"))));
            csv.append("\r\n");
            for (WorkHistory entry : entries) {
                models.MyPesticide definition = entry.getPesticide();
                models.PesticideRegistration master = definition == null ? null : definition.getPesticideRegistration();
                csv.append(String.join(",",
                        utils.CsvUtils.escape(entry.getDate() == null ? "" : entry.getDate().toString()),
                        utils.CsvUtils.escape(entry.getField() == null ? "" : entry.getField().getName()),
                        utils.CsvUtils.escape(entry.getCrop() == null ? "" : entry.getCrop().getName()),
                        utils.CsvUtils.escape(master == null || master.getPesticideName() == null ? "" : master.getPesticideName()),
                        utils.CsvUtils.escape(master == null || master.getRegistrationNumber() == null ? "" : master.getRegistrationNumber()),
                        utils.CsvUtils.escape(definition == null || definition.getDilution() == null ? "" : definition.getDilution()),
                        utils.CsvUtils.escape(definition == null || definition.getSprayVolume() == null ? "" : definition.getSprayVolume()),
                        utils.CsvUtils.escape(entry.getContent()),
                        utils.CsvUtils.escape(entry.getUser() == null ? "" : entry.getUser().getUsername())));
                csv.append("\r\n");
            }
            return ok(csv.toString())
                    .as("text/csv; charset=UTF-8")
                    .withHeader("Content-Disposition", "attachment; filename=\"pesticide-applications-" + targetYear + ".csv\"");
        }, classLoaderExecutionContext.current());
    }
}