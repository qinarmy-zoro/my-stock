package io.zoro.stock.dao;

import io.army.dao.SyncBaseDao;

import java.util.List;

/// Marker interface for all stock DAOs backed by Army's synchronous session.
///
/// Adds PostgreSQL `ON CONFLICT DO NOTHING` insert helpers on top of the Army
/// `SyncBaseDao` CRUD contract.
public interface BaseDao extends SyncBaseDao {


    /// Insert a batch with `ON CONFLICT DO NOTHING`.
    ///
    /// Conflicting rows are skipped individually; non-conflicting rows are inserted.
    /// An empty list is a no-op.
    ///
    /// @param domainList entities to insert; all elements must be the same entity type
    /// @param <T>        entity type
    <T> void batchSaveWithOnConflictDoNothing(List<T> domainList);

}
