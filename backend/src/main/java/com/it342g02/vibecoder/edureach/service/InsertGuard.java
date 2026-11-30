package com.it342g02.vibecoder.edureach.service;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inserts a row in its own small transaction. When two requests try to insert the same thing at the
 * same moment, the database's unique constraint rejects one of them; because this runs separately,
 * the caller can catch that error and carry on instead of losing its whole transaction.
 */
@Component
public class InsertGuard {

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public <T> void insert(JpaRepository<T, Long> repository, T entity) {
        repository.saveAndFlush(entity);
    }
}
