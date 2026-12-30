package utils;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Pure logic for the periodic backup reminder (issue #116).
 */
public final class BackupReminder {

    public static final long REMINDER_INTERVAL_DAYS = 30;

    private BackupReminder() {
    }

    public static boolean isDue(LocalDateTime lastBackupAt, LocalDateTime now) {
        return lastBackupAt == null || lastBackupAt.isBefore(now.minusDays(REMINDER_INTERVAL_DAYS));
    }

    public static long daysSince(LocalDateTime lastBackupAt, LocalDateTime now) {
        if (lastBackupAt == null) {
            return 0;
        }
        return ChronoUnit.DAYS.between(lastBackupAt, now);
    }
}
