/*
 * Copyright © 2012 ecuacion.jp (info@ecuacion.jp)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package jp.ecuacion.splib.jpa.repository;

import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.SingularAttribute;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.query.Param;

/**
 * Provides repository methods needed for soft delete, and the methods by ID
 *     ({@code findById}, {@code deleteById}, {@code getReferenceById} and so on)
 *     restricted by Hibernate filters.
 *
 * @param <T> The entity class
 * @param <I> The data type of the surrogate key, like {@code Long}.
 */
@NoRepositoryBean
public interface SplibRepository<T, I> extends JpaRepository<T, I>, JpaSpecificationExecutor<T> {

  /**
   * Finds the record by its ID, restricted by Hibernate filters (group, soft delete,
   *     admin scope and so on).
   *
   * <p>The standard {@code findById} loads the record directly by its primary key,
   *     to which Hibernate filters don't apply by default. This method selects it
   *     with a criteria query instead, to which they apply.</p>
   *
   * <p>The ID attribute is obtained from the JPA metamodel, so its name doesn't matter
   *     (like {@code accId}). Entities with a composite key are not supported.</p>
   *
   * @param id id
   * @return Optional of the entity.
   */
  @Override
  default Optional<T> findById(I id) {
    return findOne(byId(id));
  }

  /**
   * Deletes the record by its ID, restricted by Hibernate filters.
   *
   * <p>The standard {@code deleteById} finds the record with {@code EntityManager.find},
   *     to which Hibernate filters don't apply. This method finds it with
   *     {@link #findById(Object)} instead, and does nothing if it's not found.</p>
   *
   * @param id id
   */
  @Override
  default void deleteById(I id) {
    findById(id).ifPresent(this::delete);
  }

  /**
   * Deletes the records by their IDs, restricted by Hibernate filters.
   *
   * <p>The standard {@code deleteAllById} calls its own {@code deleteById},
   *     not {@link #deleteById(Object)} of this interface.</p>
   *
   * @param ids ids
   */
  @Override
  default void deleteAllById(Iterable<? extends I> ids) {
    for (I id : ids) {
      deleteById(id);
    }
  }

  /**
   * Returns the record by its ID, restricted by Hibernate filters.
   *
   * <p>The standard {@code getReferenceById} returns a lazy proxy without accessing the database,
   *     to which Hibernate filters can't apply. This method selects the record
   *     with {@link #findById(Object)} instead, so it accesses the database right away
   *     and returns the entity itself, not a proxy.</p>
   *
   * @param id id
   * @return the entity
   * @throws EntityNotFoundException when the record is not found
   */
  @Override
  default T getReferenceById(I id) {
    return findById(id).orElseThrow(() -> new EntityNotFoundException(
        "Record not found, or restricted by Hibernate filters. id: " + id));
  }

  /**
   * Returns the record by its ID, restricted by Hibernate filters.
   *
   * <p>The standard {@code getById} calls its own {@code getReferenceById},
   *     not {@link #getReferenceById(Object)} of this interface.</p>
   *
   * @param id id
   * @return the entity
   * @deprecated use {@link #getReferenceById(Object)} instead.
   */
  @Deprecated
  @Override
  default T getById(I id) {
    return getReferenceById(id);
  }

  /**
   * Returns the record by its ID, restricted by Hibernate filters.
   *
   * <p>The standard {@code getOne} calls its own {@code getReferenceById},
   *     not {@link #getReferenceById(Object)} of this interface.</p>
   *
   * @param id id
   * @return the entity
   * @deprecated use {@link #getReferenceById(Object)} instead.
   */
  @Deprecated
  @Override
  default T getOne(I id) {
    return getReferenceById(id);
  }

  private static <T> Specification<T> byId(Object id) {
    return (root, query, cb) -> {
      EntityType<T> model = root.getModel();
      SingularAttribute<? super T, ?> idAttr = model.getId(model.getIdType().getJavaType());
      return cb.equal(root.get(idAttr), id);
    };
  }

  /**
   * Is used to physical-delete soft-deleted records.
   * 
   * @param entity entity
   * @return Optional of the entity.
   */
  Optional<T> findByIdAndSoftDeleteFieldTrueFromAllGroups(@Param("entity") @NonNull T entity);

  /**
   * Is used to physical-delete soft-deleted records.
   * 
   * @param entity entity
   * @return Optional of the entity.
   */
  Optional<T> findByNaturalKeyAndSoftDeleteFieldTrueFromAllGroups(
      @Param("entity") @NonNull T entity);

  /**
   * Is used to physical-delete soft-deleted records.
   * 
   * @param entity entity
   */
  @Modifying
  void deleteByIdAndSoftDeleteFieldTrueFromAllGroups(@Param("entity") @NonNull T entity);

}
