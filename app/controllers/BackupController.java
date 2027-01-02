package controllers;

import actions.Authenticated;
import actions.AuthenticatedAction;
import actions.GlobalConfig;
import forms.BackupImportForm;
import models.Crop;
import models.Field;
import models.MyPesticide;
import models.PesticideRegistration;
import models.SoilDiagnostic;
import models.User;
import models.WorkHistory;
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
import repositoryies.PesticideRepository;
import repositoryies.SoilDiagnosticRepository;
import repositoryies.UserRepository;
import repositoryies.WorkHistoryRepository;
import utils.BackupImport;
import utils.BackupJson;
import views.html.backup.exportPage;
import views.html.backup.importPage;

import javax.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Full backup export and import (issue #116): downloads every record
 * owned by the current user as one JSON document, and restores every
 * exported record type from such a document.
 */
@Authenticated
@GlobalConfig
public class BackupController extends Controller {

    private final CropRepository cropRepository;
    private final FieldRepository fieldRepository;
    private final WorkHistoryRepository workHistoryRepository;
    private final SoilDiagnosticRepository soilDiagnosticRepository;
    private final MyPesticideRepository myPesticideRepository;
    private final PesticideRepository pesticideRepository;
    private final ClassLoaderExecutionContext classLoaderExecutionContext;
    private final FormFactory formFactory;
    private final MessagesApi messagesApi;
    private final UserRepository userRepository;

    @Inject
    public BackupController(CropRepository cropRepository,
                            FieldRepository fieldRepository,
                            WorkHistoryRepository workHistoryRepository,
                            SoilDiagnosticRepository soilDiagnosticRepository,
                            MyPesticideRepository myPesticideRepository,
                            PesticideRepository pesticideRepository,
                            ClassLoaderExecutionContext classLoaderExecutionContext,
                            FormFactory formFactory,
                            MessagesApi messagesApi,
                            UserRepository userRepository) {
        this.cropRepository = cropRepository;
        this.fieldRepository = fieldRepository;
        this.workHistoryRepository = workHistoryRepository;
        this.soilDiagnosticRepository = soilDiagnosticRepository;
        this.myPesticideRepository = myPesticideRepository;
        this.pesticideRepository = pesticideRepository;
        this.classLoaderExecutionContext = classLoaderExecutionContext;
        this.formFactory = formFactory;
        this.messagesApi = messagesApi;
        this.userRepository = userRepository;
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
            myPesticideRepository.listByUser(userId).thenComposeAsync(myPesticides -> {
                String json = BackupJson.build(user.getUsername(), crops, fields, workHistories, soilDiagnostics, myPesticides);
                // Record the export for the periodic backup reminder
                // (issue #116) before responding, but never let the
                // bookkeeping break the download itself.
                return userRepository.recordBackupExport(userId, LocalDateTime.now())
                        .exceptionally(e -> null)
                        .thenApply(v -> ok(json)
                                .as("application/json; charset=UTF-8")
                                .withHeader("Content-Disposition", "attachment; filename=\"open-agriculture-diary-backup.json\""));
            }, classLoaderExecutionContext.current())))));
    }

    /**
     * Display the backup export confirmation page; the download itself
     * starts only from the explicit button (issue #136).
     */
    public Result showExport(Http.Request request) {
        return ok(exportPage.render(request, messagesApi.preferred(request)));
    }

    /**
     * Display the backup import form (issue #116, import increment).
     */
    public Result showImport(Http.Request request) {
        Form<BackupImportForm> importForm = formFactory.form(BackupImportForm.class);
        return ok(importPage.render(importForm, request, messagesApi.preferred(request)));
    }

    /**
     * Restore every exported record type from an uploaded backup JSON
     * (issue #116, import increments). References between records are
     * remapped to the newly created records; my-pesticide definitions
     * are linked to the pesticide registration master by registration
     * number, and entries whose master or referenced record cannot be
     * restored are skipped and counted in the result message. Records
     * are always created as new records owned by the current user, so
     * importing never overwrites existing data.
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
        if (fatal || (parsed.isEmpty() && !parsed.errors.isEmpty())) {
            return CompletableFuture.completedFuture(
                    badRequest(importPage.render(
                            importForm.withError("file", messages.apply("backup.import.error.invalid")),
                            request, messages)));
        }
        User user = getCurrentUser(request);
        // Source id (in the backup file) -> newly created record id.
        Map<Long, Long> cropIds = new HashMap<>();
        Map<Long, Long> fieldIds = new HashMap<>();
        Map<Long, Long> myPesticideIds = new HashMap<>();
        AtomicInteger skipped = new AtomicInteger(parsed.errors.size());
        AtomicInteger workHistoryCount = new AtomicInteger();
        AtomicInteger soilDiagnosticCount = new AtomicInteger();
        AtomicInteger myPesticideCount = new AtomicInteger();

        CompletionStage<Void> chain = CompletableFuture.completedFuture(null);
        for (int i = 0; i < parsed.crops.size(); i++) {
            Crop crop = parsed.crops.get(i);
            Long sourceId = parsed.cropSourceIds.get(i);
            crop.setUser(user);
            chain = chain.thenCompose(v -> cropRepository.insertForImport(crop).thenApply(id -> {
                if (sourceId != null) {
                    cropIds.put(sourceId, id);
                }
                return (Void) null;
            }));
        }
        for (int i = 0; i < parsed.fields.size(); i++) {
            Field field = parsed.fields.get(i);
            Long sourceId = parsed.fieldSourceIds.get(i);
            field.setUser(user);
            chain = chain.thenCompose(v -> fieldRepository.insertForImport(field).thenApply(id -> {
                if (sourceId != null) {
                    fieldIds.put(sourceId, id);
                }
                return (Void) null;
            }));
        }
        for (BackupImport.ParsedMyPesticide entry : parsed.myPesticides) {
            chain = chain.thenCompose(v -> pesticideRepository.findByRegistrationNumber(entry.registrationNumber)
                    .thenCompose(found -> {
                        if (found.isEmpty()) {
                            // The master record is not registered on this
                            // instance, so the definition cannot be linked.
                            skipped.incrementAndGet();
                            return CompletableFuture.completedFuture((Void) null);
                        }
                        MyPesticide definition = entry.definition;
                        PesticideRegistration registration = new PesticideRegistration();
                        registration.setId(found.get().getId());
                        definition.setPesticideRegistration(registration);
                        definition.setUser(user);
                        return myPesticideRepository.insertForImport(definition).thenApply(id -> {
                            if (entry.sourceId != null) {
                                myPesticideIds.put(entry.sourceId, id);
                            }
                            myPesticideCount.incrementAndGet();
                            return (Void) null;
                        });
                    }));
        }
        for (BackupImport.ParsedSoilDiagnostic entry : parsed.soilDiagnostics) {
            chain = chain.thenCompose(v -> {
                SoilDiagnostic diagnostic = entry.diagnostic;
                if (entry.sourceFieldId != null) {
                    Long newFieldId = fieldIds.get(entry.sourceFieldId);
                    if (newFieldId == null) {
                        skipped.incrementAndGet();
                        return CompletableFuture.completedFuture((Void) null);
                    }
                    Field field = new Field();
                    field.setId(newFieldId);
                    diagnostic.setField(field);
                }
                diagnostic.setUser(user);
                return soilDiagnosticRepository.insertForImport(diagnostic).thenApply(id -> {
                    soilDiagnosticCount.incrementAndGet();
                    return (Void) null;
                });
            });
        }
        for (BackupImport.ParsedWorkHistory entry : parsed.workHistories) {
            chain = chain.thenCompose(v -> {
                WorkHistory workHistory = entry.workHistory;
                if (entry.sourceFieldId != null) {
                    Long newFieldId = fieldIds.get(entry.sourceFieldId);
                    if (newFieldId == null) {
                        skipped.incrementAndGet();
                        return CompletableFuture.completedFuture((Void) null);
                    }
                    Field field = new Field();
                    field.setId(newFieldId);
                    workHistory.setField(field);
                }
                if (entry.sourceCropId != null) {
                    Long newCropId = cropIds.get(entry.sourceCropId);
                    if (newCropId == null) {
                        skipped.incrementAndGet();
                        return CompletableFuture.completedFuture((Void) null);
                    }
                    Crop crop = new Crop();
                    crop.setId(newCropId);
                    workHistory.setCrop(crop);
                }
                if (entry.sourcePesticideId != null) {
                    Long newPesticideId = myPesticideIds.get(entry.sourcePesticideId);
                    if (newPesticideId == null) {
                        skipped.incrementAndGet();
                        return CompletableFuture.completedFuture((Void) null);
                    }
                    MyPesticide pesticide = new MyPesticide();
                    pesticide.setId(newPesticideId);
                    workHistory.setPesticide(pesticide);
                }
                workHistory.setUser(user);
                return workHistoryRepository.insertForImport(workHistory).thenApply(id -> {
                    workHistoryCount.incrementAndGet();
                    return (Void) null;
                });
            });
        }
        int cropCount = parsed.crops.size();
        int fieldCount = parsed.fields.size();
        return chain.thenApplyAsync(v -> redirect(routes.BackupController.showImport())
                .flashing("success", messages.apply("backup.import.success",
                        cropCount, fieldCount, workHistoryCount.get(), soilDiagnosticCount.get(),
                        myPesticideCount.get(), skipped.get())),
                classLoaderExecutionContext.current());
    }
}
