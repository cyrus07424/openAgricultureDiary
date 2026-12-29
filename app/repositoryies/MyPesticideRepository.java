package repositoryies;

import io.ebean.DB;
import io.ebean.Model;
import io.ebean.PagedList;
import io.ebean.Transaction;
import models.MyPesticide;

import javax.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletionStage;

import static java.util.concurrent.CompletableFuture.supplyAsync;

/**
 * A repository that executes database operations for a user's own
 * pesticide definitions in a different execution context.
 */
public class MyPesticideRepository {

    private final DatabaseExecutionContext executionContext;

    @Inject
    public MyPesticideRepository(DatabaseExecutionContext executionContext) {
        this.executionContext = executionContext;
    }

    /**
     * Return a paged list of pesticide definitions for a specific user
     */
    public CompletionStage<PagedList<MyPesticide>> pageByUser(int page, int pageSize, String sortBy, String order, String filter, Long userId) {
        return supplyAsync(() ->
                DB.find(MyPesticide.class)
                    .fetch("pesticideRegistration")
                    .fetch("user")
                    .where()
                    .eq("user.id", userId)
                    .or()
                        .icontains("dilution", filter)
                        .icontains("pesticideRegistration.pesticideName", filter)
                    .endOr()
                    .orderBy(sortBy + " " + order + ", id " + order)
                    .setFirstRow(page * pageSize)
                    .setMaxRows(pageSize)
                    .findPagedList(), executionContext);
    }

    public CompletionStage<List<MyPesticide>> listByUser(Long userId) {
        return supplyAsync(() -> DB.find(MyPesticide.class)
                .fetch("pesticideRegistration")
                .fetch("user")
                .where().eq("user.id", userId)
                .orderBy("id")
                .setMaxRows(10000)
                .findList(), executionContext);
    }

    /**
     * Lookup a pesticide definition by ID and ensure it belongs to the specified user
     */
    public CompletionStage<Optional<MyPesticide>> lookupByUser(Long id, Long userId) {
        return supplyAsync(() ->
                DB.find(MyPesticide.class)
                    .fetch("pesticideRegistration")
                    .fetch("user")
                    .where()
                    .eq("id", id)
                    .eq("user.id", userId)
                    .findOneOrEmpty(), executionContext);
    }

    /**
     * Deduct the estimated amount for one application from the stock
     * of a definition belonging to the specified user. Returns false
     * when the definition is not found or no deduction can be computed.
     */
    public CompletionStage<Boolean> deductStockForApplication(Long id, Long userId) {
        return supplyAsync(() -> {
            Transaction txn = DB.beginTransaction();
            boolean deducted = false;
            try {
                MyPesticide saved = DB.find(MyPesticide.class)
                        .fetch("user")
                        .where()
                        .eq("id", id)
                        .eq("user.id", userId)
                        .findOne();
                if (saved != null) {
                    deducted = saved.deductEstimatedStock();
                }
                txn.commit();
            } finally {
                txn.end();
            }
            return deducted;
        }, executionContext);
    }

    /**
     * Return the estimated amount for one application to the stock of
     * a definition belonging to the specified user; the inverse of
     * {@link #deductStockForApplication(Long, Long)}. Returns false
     * when the definition is not found or no restoration can be
     * computed.
     */
    public CompletionStage<Boolean> restoreStockForApplication(Long id, Long userId) {
        return supplyAsync(() -> {
            Transaction txn = DB.beginTransaction();
            boolean restored = false;
            try {
                MyPesticide saved = DB.find(MyPesticide.class)
                        .fetch("user")
                        .where()
                        .eq("id", id)
                        .eq("user.id", userId)
                        .findOne();
                if (saved != null) {
                    restored = saved.restoreEstimatedStock();
                }
                txn.commit();
            } finally {
                txn.end();
            }
            return restored;
        }, executionContext);
    }

    public CompletionStage<Long> insert(MyPesticide myPesticide) {
        return supplyAsync(() -> {
            myPesticide.save();
            return myPesticide.getId();
        }, executionContext);
    }

    private static final java.util.concurrent.atomic.AtomicLong IMPORT_ID = new java.util.concurrent.atomic.AtomicLong();

    /**
     * Insert a definition restored from a backup import (issue #116).
     * Ids are monotonic so several records restored in the same
     * millisecond cannot collide.
     */
    public CompletionStage<Long> insertForImport(MyPesticide myPesticide) {
        return supplyAsync(() -> {
            long id = IMPORT_ID.updateAndGet(last -> Math.max(last + 1, System.currentTimeMillis()));
            myPesticide.setId(id);
            DB.insert(myPesticide);
            return myPesticide.getId();
        }, executionContext);
    }

    /**
     * Update a pesticide definition ensuring it belongs to the specified user
     */
    public CompletionStage<Optional<Long>> updateByUser(Long id, MyPesticide newData, Long userId) {
        return supplyAsync(() -> {
            Transaction txn = DB.beginTransaction();
            Optional<Long> value = Optional.empty();
            try {
                MyPesticide saved = DB.find(MyPesticide.class)
                        .fetch("user")
                        .where()
                        .eq("id", id)
                        .eq("user.id", userId)
                        .findOne();
                if (saved != null) {
                    saved.update(newData);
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
     * Delete a pesticide definition ensuring it belongs to the specified user
     */
    public CompletionStage<Boolean> deleteByUser(Long id, Long userId) {
        return supplyAsync(() -> {
            try {
                Optional<MyPesticide> optional = DB.find(MyPesticide.class)
                        .fetch("user")
                        .where()
                        .eq("id", id)
                        .eq("user.id", userId)
                        .findOneOrEmpty();
                optional.ifPresent(Model::delete);
                return optional.isPresent();
            } catch (Exception e) {
                return false;
            }
        }, executionContext);
    }

    /**
     * Get options for pesticide definitions belonging to a specific user,
     * for use in selection lists.
     */
    public CompletionStage<Map<String, String>> optionsByUser(Long userId) {
        return supplyAsync(() -> DB.find(MyPesticide.class)
                .fetch("pesticideRegistration")
                .where()
                .eq("user.id", userId)
                .orderBy("id")
                .findList(), executionContext)
                .thenApply(list -> {
                    Map<String, String> options = new LinkedHashMap<>();
                    for (MyPesticide p : list) {
                        options.put(p.getId().toString(), p.getDisplayLabel());
                    }
                    return options;
                });
    }
}
