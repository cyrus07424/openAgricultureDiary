package controllers;

import actions.Authenticated;
import actions.AuthenticatedAction;
import actions.GlobalConfig;
import play.i18n.MessagesApi;
import play.libs.concurrent.ClassLoaderExecutionContext;
import play.mvc.Controller;
import play.mvc.Http;
import play.mvc.Result;
import repositoryies.CropRepository;
import repositoryies.FieldRepository;
import repositoryies.UserRepository;
import repositoryies.WorkHistoryRepository;
import utils.BackupReminder;

import javax.inject.Inject;
import java.time.LocalDateTime;
import java.util.concurrent.CompletionStage;

@Authenticated
@GlobalConfig
public class DashboardController extends Controller {
    private final FieldRepository fields;
    private final CropRepository crops;
    private final WorkHistoryRepository work;
    private final UserRepository users;
    private final MessagesApi messages;
    private final ClassLoaderExecutionContext executionContext;

    @Inject
    public DashboardController(FieldRepository fields, CropRepository crops,
                               WorkHistoryRepository work, MessagesApi messages,
                               UserRepository users,
                               ClassLoaderExecutionContext executionContext) {
        this.fields = fields;
        this.crops = crops;
        this.work = work;
        this.users = users;
        this.messages = messages;
        this.executionContext = executionContext;
    }

    public CompletionStage<Result> index(Http.Request request) {
        Long userId = request.attrs().get(AuthenticatedAction.USER_KEY).getId();
        return fields.listByUser(userId).thenCombine(
                crops.pageByUser(0, 1, "name", "asc", "", userId),
                (fieldList, cropPage) -> new java.util.AbstractMap.SimpleImmutableEntry<>(fieldList, cropPage.getTotalCount()))
            .thenCombine(work.pageByUser(0, 6, "date", "desc", "", userId),
                (summary, workPage) -> new java.util.AbstractMap.SimpleImmutableEntry<>(summary, workPage))
            .thenCombineAsync(users.findById(userId),
                (data, userOpt) -> {
                    LocalDateTime lastBackupAt = userOpt.map(u -> u.getLastBackupAt()).orElse(null);
                    boolean backupReminderDue = BackupReminder.isDue(lastBackupAt, LocalDateTime.now());
                    return ok(views.html.dashboard.render(
                        data.getKey().getKey(), data.getKey().getValue(), data.getValue(),
                        backupReminderDue, lastBackupAt, request, messages.preferred(request)));
                },
                executionContext.current());
    }
}
