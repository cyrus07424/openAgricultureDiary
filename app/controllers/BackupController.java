package controllers;

import actions.Authenticated;
import actions.AuthenticatedAction;
import actions.GlobalConfig;
import models.User;
import play.libs.concurrent.ClassLoaderExecutionContext;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repositoryies.CropRepository;
import repositoryies.FieldRepository;
import repositoryies.MyPesticideRepository;
import repositoryies.SoilDiagnosticRepository;
import repositoryies.WorkHistoryRepository;
import utils.BackupJson;

import javax.inject.Inject;
import java.util.concurrent.CompletionStage;

/**
 * Full backup export (issue #116, export increment): downloads every
 * record owned by the current user as one JSON document. Import is
 * not part of this increment.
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

    @Inject
    public BackupController(CropRepository cropRepository,
                            FieldRepository fieldRepository,
                            WorkHistoryRepository workHistoryRepository,
                            SoilDiagnosticRepository soilDiagnosticRepository,
                            MyPesticideRepository myPesticideRepository,
                            ClassLoaderExecutionContext classLoaderExecutionContext) {
        this.cropRepository = cropRepository;
        this.fieldRepository = fieldRepository;
        this.workHistoryRepository = workHistoryRepository;
        this.soilDiagnosticRepository = soilDiagnosticRepository;
        this.myPesticideRepository = myPesticideRepository;
        this.classLoaderExecutionContext = classLoaderExecutionContext;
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
}
