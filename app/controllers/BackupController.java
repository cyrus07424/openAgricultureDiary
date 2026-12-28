package controllers;

import actions.Authenticated;
import actions.AuthenticatedAction;
import actions.GlobalConfig;
import forms.BackupImportForm;
import models.Crop;
import models.Field;
import models.User;
import play.data.Form;
import play.data.FormFactory;
import play.i18n.Messages;
import play.i18n.MessagesApi;
import play.libs.Files;
import play.libs.concurrent.ClassLoaderExecutionContext;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repositoryies.CropRepository;
import repositoryies.FieldRepository;
import repositoryies.MyPesticideRepository;
import repositoryies.SoilDiagnosticRepository;
import repositoryies.WorkHistoryRepository;
import utils.BackupImport;
import utils.BackupJson;
import views.html.backup.importPage;

import javax.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Full backup export and import (issue #116): downloads every record
 * owned by the current user as one JSON document, and restores crops
 * and fields from such a document (other record types are deferred).
 */
@Authenticated
@GlobalConfig
public class BackupController extends Controller {

    private final CropRepository cropRepository;
    private final FieldRepository fieldRepository;
    private final WorkHistoryRepository workHistoryRepository;
    private final SoilDiagnosticRepository soilDiagnosticRepository;
    private final MyPesticideRepository myPesticideRepository;
    private final ClassLoaderExecutionContext classLoaderExecutionContext;
    private final FormFactory formFactory;
    private final MessagesApi messagesApi;

    @Inject
    public BackupController(CropRepository cropRepository,
                            FieldRepository fieldRepository,
                            WorkHistoryRepository workHistoryRepository,
                            SoilDiagnosticRepository soilDiagnosticRepository,
                            MyPesticideRepository myPesticideRepository,
                            ClassLoaderExecutionContext classLoaderExecutionContext,
                            FormFactory formFactory,
                            MessagesApi messagesApi) {
        this.cropRepository = cropRepository;
        this.fieldRepository = fieldRepository;
        this.workHistoryRepository = workHistoryRepository;
        this.soilDiagnosticRepository = soilDiagnosticRepository;
        this.myPesticideRepository = myPesticideRepository;
        this.classLoaderExecutionContext = classLoaderExecutionContext;
        this.formFactory = formFactory;
        this.messagesApi = messagesApi;
    }

    private User getCurrentUser(Http.Request request) {
        return request.attrs().get(AuthenticatedAction.USER_KEY);
    }

    public CompletionStage<Result> exportJson(Http.Request request) {
        User user = getCurrentUser(request);
        Long userId = user.getId();
        return cropRepository.listByUser(userId).thenCompose(crops ->
            fieldRepository.listByUser(userId).thenCompose(fields ->
            workHistoryRepository.listByUser("date", "asc", "", userId).thenCompose(workHistories ->
            soilDiagnosticRepository.listByUser(userId).thenCompose(soilDiagnostics ->
            myPesticideRepository.listByUser(userId).thenApplyAsync(myPesticides -> {
                String json = BackupJson.build(user.getUsername(), crops, fields, workHistories, soilDiagnostics, myPesticides);
                return ok(json)
                        .as("application/json; charset=UTF-8")
                        .withHeader("Content-Disposition", "attachment; filename=\"open-agriculture-diary-backup.json\"");
            }, classLoaderExecutionContext.current())))));
    }

    /**
     * Display the backup import form (issue #116, import increment).
     */
    public Result showImport(Http.Request request) {
        Form<BackupImportForm> importForm = formFactory.form(BackupImportForm.class);
        return ok(importPage.render(importForm, request, messagesApi.preferred(request)));
    }

    /**
     * Restore crops and fields from an uploaded backup JSON (issue #116,
     * import increment). Work histories, soil diagnostics and
     * my-pesticide definitions are not restored yet; the result message
     * reports how many were deferred. Records are always created as new
     * records owned by the current user, so importing never overwrites
     * existing data.
     */
    public CompletionStage<Result> importJson(Http.Request request) {
        Messages messages = messagesApi.preferred(request);
        Form<BackupImportForm> importForm = formFactory.form(BackupImportForm.class);
        Http.MultipartFormData<Files.TemporaryFile> body = request.body().asMultipartFormData();
        Http.MultipartFormData.FilePart<Files.TemporaryFile> file = body == null ? null : body.getFile("file");
        if (file == null) {
            return CompletableFuture.completedFuture(
                    badRequest(importPage.render(
                            importForm.withError("file", messages.apply("backup.import.error.nofile")),
                            request, messages)));
        }
        String content;
        try {
            Path filePath = file.getRef().path();
            content = new String(java.nio.file.Files.readAllBytes(filePath), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(
                    badRequest(importPage.render(
                            importForm.withError("file", messages.apply("backup.import.error.invalid")),
                            request, messages)));
        }
        BackupImport.Parsed parsed = BackupImport.parse(content);
        boolean fatal = parsed.errors.contains("invalid-json")
                || parsed.errors.contains("invalid-format")
                || parsed.errors.contains("unsupported-version");
        if (fatal || (parsed.crops.isEmpty() && parsed.fields.isEmpty() && !parsed.errors.isEmpty())) {
            return CompletableFuture.completedFuture(
                    badRequest(importPage.render(
                            importForm.withError("file", messages.apply("backup.import.error.invalid")),
                            request, messages)));
        }
        User user = getCurrentUser(request);
        CompletionStage<Void> chain = CompletableFuture.completedFuture(null);
        for (Crop crop : parsed.crops) {
            crop.setUser(user);
            chain = chain.thenCompose(v -> cropRepository.insertForImport(crop).thenApply(id -> (Void) null));
        }
        for (Field field : parsed.fields) {
            field.setUser(user);
            chain = chain.thenCompose(v -> fieldRepository.insertForImport(field).thenApply(id -> (Void) null));
        }
        int cropCount = parsed.crops.size();
        int fieldCount = parsed.fields.size();
        int skippedCount = parsed.errors.size();
        int deferredCount = parsed.deferredCount;
        return chain.thenApplyAsync(v -> redirect(routes.BackupController.showImport())
                .flashing("success", messages.apply("backup.import.success", cropCount, fieldCount, skippedCount, deferredCount)),
                classLoaderExecutionContext.current());
    }
}
