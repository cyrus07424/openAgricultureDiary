package repositoryies;

import io.ebean.DB;
import io.ebean.PagedList;
import io.ebean.Transaction;
import models.WorkHistory;

import javax.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletionStage;

import static java.util.concurrent.CompletableFuture.supplyAsync;

/**
 * A repository that executes work history database operations in a different
 * execution context.
 */
public class WorkHistoryRepository {

    private final DatabaseExecutionContext executionContext;

    @Inject
    public WorkHistoryRepository(DatabaseExecutionContext executionContext) {
        this.executionContext = executionContext;
    }

    /**
     * Return a paged list of work history for a specific user
     */
    public CompletionStage<PagedList<WorkHistory>> pageByUser(int page, int pageSize, String sortBy, String order, String filter, Long userId) {
        return supplyAsync(() ->
                DB.find(WorkHistory.class)
                    .fetch("user")
                    .fetch("field")
                    .fetch("crop")
                    .fetch("pesticide")
                    .fetch("pesticide.pesticideRegistration")
                    .where()
                    .eq("user.id", userId)
                    .ilike("content", "%" + filter + "%")
                    .orderBy(sortBy + " " + order + ", id " + order)
                    .setFirstRow(page * pageSize)
                    .setMaxRows(pageSize)
                    .findPagedList(), executionContext);
    }

    /**
     * Return all work history entries for a specific user (no paging),
     * using the same sort order and filter as the paginated list.
     */
    public CompletionStage<List<WorkHistory>> listByUser(String sortBy, String order, String filter, Long userId) {
        return supplyAsync(() ->
                DB.find(WorkHistory.class)
                    .fetch("user")
                    .fetch("field")
                    .fetch("crop")
                    .fetch("pesticide")
                    .fetch("pesticide.pesticideRegistration")
                    .where()
                    .eq("user.id", userId)
                    .ilike("content", "%" + filter + "%")
                    .orderBy(sortBy + " " + order + ", id " + order)
                    .setMaxRows(10000)
                    .findList(), executionContext);
    }

    /**
     * Return the work history entries of a user that record a pesticide
     * application (a pesticide definition is linked), within one calendar
     * year, oldest first.
     */
    public CompletionStage<List<WorkHistory>> pesticideApplicationsByUser(Long userId, int year) {
        return supplyAsync(() ->
                DB.find(WorkHistory.class)
                    .fetch("user")
                    .fetch("field")
                    .fetch("crop")
                    .fetch("pesticide")
                    .fetch("pesticide.pesticideRegistration")
                    .where()
                    .eq("user.id", userId)
                    .isNotNull("pesticide")
                    .ge("date", java.time.LocalDate.of(year, 1, 1))
                    .lt("date", java.time.LocalDate.of(year + 1, 1, 1))
                    .orderBy("date asc, id asc")
                    .setMaxRows(10000)
                    .findList(), executionContext);
    }

    /**
     * Return the distinct years in which the user recorded pesticide
     * applications, most recent first.
     */
    public CompletionStage<List<Integer>> pesticideApplicationYears(Long userId) {
        return supplyAsync(() -> {
            List<WorkHistory> entries = DB.find(WorkHistory.class)
                    .select("date")
                    .where()
                    .eq("user.id", userId)
                    .isNotNull("pesticide")
                    .orderBy("date desc")
                    .setMaxRows(10000)
                    .findList();
            java.util.LinkedHashSet<Integer> years = new java.util.LinkedHashSet<>();
            for (WorkHistory entry : entries) {
                if (entry.getDate() != null) {
                    years.add(entry.getDate().getYear());
                }
            }
            return new java.util.ArrayList<>(years);
        }, executionContext);
    }

    public CompletionStage<Optional<WorkHistory>> lookup(Long id) {
        return supplyAsync(() -> DB.find(WorkHistory.class).setId(id).findOneOrEmpty(), executionContext);
    }

    /**
     * Lookup a work history by ID and ensure it belongs to the specified user
     */
    public CompletionStage<Optional<WorkHistory>> lookupByUser(Long id, Long userId) {
        return supplyAsync(() -> 
                DB.find(WorkHistory.class)
                    .fetch("field")
                    .fetch("crop")
                    .fetch("pesticide")
                    .fetch("user")
                    .where()
                    .eq("id", id)
                    .eq("user.id", userId)
                    .findOneOrEmpty(), executionContext);
    }

    public CompletionStage<Optional<Long>> update(Long id, WorkHistory newWorkHistoryData) {
        return supplyAsync(() -> {
            Transaction txn = DB.beginTransaction();
            Optional<Long> value = Optional.empty();
            try {
                WorkHistory savedWorkHistory = DB.find(WorkHistory.class).setId(id).findOne();
                if (savedWorkHistory != null) {
                    savedWorkHistory.update(newWorkHistoryData);
                    txn.commit();
                    value = Optional.of(id);
                }
            } finally {
                txn.end();
            }
            return value;
        }, executionContext);
    }

    /**
     * Update a work history ensuring it belongs to the specified user
     */
    public CompletionStage<Optional<Long>> updateByUser(Long id, WorkHistory newWorkHistoryData, Long userId) {
        return supplyAsync(() -> {
            Transaction txn = DB.beginTransaction();
            Optional<Long> value = Optional.empty();
            try {
                WorkHistory savedWorkHistory = DB.find(WorkHistory.class)
                        .fetch("user")
                        .where()
                        .eq("id", id)
                        .eq("user.id", userId)
                        .findOne();
                if (savedWorkHistory != null) {
                    savedWorkHistory.update(newWorkHistoryData);
                    txn.commit();
                    value = Optional.of(id);
                }
            } finally {
                txn.end();
            }
            return value;
        }, executionContext);
    }

    public CompletionStage<Optional<Long>> delete(Long id) {
        return supplyAsync(() -> {
            final Optional<WorkHistory> workHistoryOptional = DB.find(WorkHistory.class).setId(id).findOneOrEmpty();
            if (workHistoryOptional.isPresent()) {
                workHistoryOptional.get().delete();
                return Optional.of(id);
            }
            return Optional.empty();
        }, executionContext);
    }

    /**
     * Delete a work history ensuring it belongs to the specified user
     */
    public CompletionStage<Boolean> deleteByUser(Long id, Long userId) {
        return supplyAsync(() -> {
            final Optional<WorkHistory> workHistoryOptional = DB.find(WorkHistory.class)
                    .fetch("user")
                    .where()
                    .eq("id", id)
                    .eq("user.id", userId)
                    .findOneOrEmpty();
            if (workHistoryOptional.isPresent()) {
                workHistoryOptional.get().delete();
                return true;
            }
            return false;
        }, executionContext);
    }

    public CompletionStage<Long> insert(WorkHistory workHistory) {
        return supplyAsync(() -> {
            workHistory.save();
            return workHistory.getId();
        }, executionContext);
    }

    private static final java.util.concurrent.atomic.AtomicLong IMPORT_ID = new java.util.concurrent.atomic.AtomicLong();

    /**
     * Insert a work history entry restored from a backup import
     * (issue #116). Ids are monotonic so several records restored in
     * the same millisecond cannot collide. This bypasses the stock
     * deduction in the work history controller on purpose: restoring a
     * record must not change the current pesticide stock.
     */
    public CompletionStage<Long> insertForImport(WorkHistory workHistory) {
        return supplyAsync(() -> {
            long id = IMPORT_ID.updateAndGet(last -> Math.max(last + 1, System.currentTimeMillis()));
            workHistory.setId(id);
            DB.insert(workHistory);
            return workHistory.getId();
        }, executionContext);
    }
}