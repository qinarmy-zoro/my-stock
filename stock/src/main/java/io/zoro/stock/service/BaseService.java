package io.zoro.stock.service;

import io.army.dao.SyncBaseDao;

/// Marker interface for services backed by an Army DAO.
public interface BaseService {

    /// The DAO used by the default transaction helpers of the base service.
    SyncBaseDao getDao();

}
