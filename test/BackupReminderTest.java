import org.junit.Test;
import utils.BackupReminder;

import java.time.LocalDateTime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BackupReminderTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 5, 31, 12, 0);

    @Test
    public void dueWhenNeverExported() {
        assertTrue(BackupReminder.isDue(null, NOW));
    }

    @Test
    public void notDueWithinInterval() {
        assertFalse(BackupReminder.isDue(NOW.minusDays(29), NOW));
    }

    @Test
    public void notDueExactlyAtInterval() {
        assertFalse(BackupReminder.isDue(NOW.minusDays(30), NOW));
    }

    @Test
    public void dueAfterInterval() {
        assertTrue(BackupReminder.isDue(NOW.minusDays(31), NOW));
    }

    @Test
    public void daysSinceCountsWholeDays() {
        assertEquals(0, BackupReminder.daysSince(null, NOW));
        assertEquals(12, BackupReminder.daysSince(NOW.minusDays(12).minusHours(5), NOW));
    }
}
