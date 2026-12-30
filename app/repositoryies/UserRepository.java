package repositoryies;

import io.ebean.DB;
import io.ebean.Transaction;
import models.Crop;
import models.Field;
import models.MyPesticide;
import models.SoilDiagnostic;
import models.User;
import models.WorkHistory;

import javax.inject.Inject;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.CompletionStage;

import static java.util.concurrent.CompletableFuture.supplyAsync;

/**
 * A repository that executes user database operations in a different
 * execution context.
 */
public class UserRepository {

    private final DatabaseExecutionContext executionContext;

    @Inject
    public UserRepository(DatabaseExecutionContext executionContext) {
        this.executionContext = executionContext;
    }

    public CompletionStage<Optional<User>> findByUsername(String username) {
        return supplyAsync(() -> DB.find(User.class).where().eq("username", username).findOneOrEmpty(), executionContext);
    }

    public CompletionStage<Optional<User>> findByEmail(String email) {
        return supplyAsync(() -> DB.find(User.class).where().eq("email", email).findOneOrEmpty(), executionContext);
    }

    public CompletionStage<Optional<User>> findById(Long id) {
        return supplyAsync(() -> DB.find(User.class).setId(id).findOneOrEmpty(), executionContext);
    }

    public CompletionStage<Long> insert(User user) {
        return supplyAsync(() -> {
            user.save();
            return user.getId();
        }, executionContext);
    }

    public CompletionStage<Boolean> existsByUsername(String username) {
        return supplyAsync(() -> DB.find(User.class).where().eq("username", username).exists(), executionContext);
    }

    public CompletionStage<Boolean> existsByEmail(String email) {
        return supplyAsync(() -> DB.find(User.class).where().eq("email", email).exists(), executionContext);
    }

    public CompletionStage<Optional<User>> findByResetToken(String resetToken) {
        return supplyAsync(() -> DB.find(User.class).where().eq("resetToken", resetToken).findOneOrEmpty(), executionContext);
    }

    public CompletionStage<Void> recordBackupExport(Long userId, LocalDateTime when) {
        return supplyAsync(() -> {
            DB.find(User.class).setId(userId).findOneOrEmpty().ifPresent(user -> {
                // Keep the newest timestamp if exports race each other.
                if (user.getLastBackupAt() == null || user.getLastBackupAt().isBefore(when)) {
                    user.setLastBackupAt(when);
                    user.update();
                }
            });
            return null;
        }, executionContext);
    }

    public CompletionStage<Void> update(User user) {
        return supplyAsync(() -> {
            user.update();
            return null;
        }, executionContext);
    }

    /**
     * Delete the user and every record they own (issue #126), children first.
     */
    public CompletionStage<Void> deleteAccount(Long userId) {
        return supplyAsync(() -> {
            Transaction txn = DB.beginTransaction();
            try {
                DB.find(WorkHistory.class).where().eq("user.id", userId).delete();
                DB.find(SoilDiagnostic.class).where().eq("user.id", userId).delete();
                DB.find(MyPesticide.class).where().eq("user.id", userId).delete();
                DB.find(Crop.class).where().eq("user.id", userId).delete();
                DB.find(Field.class).where().eq("user.id", userId).delete();
                DB.find(User.class).where().eq("id", userId).delete();
                txn.commit();
            } finally {
                txn.end();
            }
            return null;
        }, executionContext);
    }
}
