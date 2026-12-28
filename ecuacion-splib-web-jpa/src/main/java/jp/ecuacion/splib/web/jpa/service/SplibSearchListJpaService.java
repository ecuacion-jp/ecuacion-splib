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
package jp.ecuacion.splib.web.jpa.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.metamodel.EntityType;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import jp.ecuacion.splib.core.container.DatetimeFormatParameters;
import jp.ecuacion.splib.jpa.entity.SplibEntity;
import jp.ecuacion.splib.web.form.SplibListForm;
import jp.ecuacion.splib.web.form.SplibSearchForm;
import jp.ecuacion.splib.web.service.SplibSearchListService;
import jp.ecuacion.splib.web.util.SplibDatetimeFormatUtil;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ResolvableType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides abstract search list service.
 * 
 * @param <FST> SplibEditForm
 * @param <FLT> SplibEditForm
 * @param <E> AbstractEntity
 */
//@formatter:off
@Transactional(rollbackFor = Exception.class)
public abstract class SplibSearchListJpaService<FST extends SplibSearchForm, 
    FLT extends SplibListForm<?>, E extends SplibEntity>
    extends SplibSearchListService<FST, FLT> implements SplibJpaServiceInterface<E> {
  //@formatter:on

  @SuppressWarnings("null")
  private HttpServletRequest request;

  @Autowired
  private void setRequest(HttpServletRequest request) {
    this.request = request;
  }

  @PersistenceContext
  @Nullable
  protected EntityManager em;

  //
  // common
  //

  /**
   * Since this is called on onload of the login screen,
   * the offset value may be null if the login screen is left open and abandoned.
   */
  @Override
  public DatetimeFormatParameters getParams() {
    return SplibDatetimeFormatUtil.getParams(request);
  }

  /**
   * Gets a localDate field (String) inside a record as a LocalDate.
   */
  protected @Nullable LocalDate localDate(String date) {
    return (date == null || date.isEmpty()) ? null
        : LocalDate.parse(date, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
  }

  /**
   * Gets a yearMonth field (String) inside a record as a YearMonth.
   */
  protected @Nullable YearMonth yearMonth(String yearMonth) {
    return (yearMonth == null || yearMonth.isEmpty()) ? null
        : YearMonth.parse(yearMonth, DateTimeFormatter.ofPattern("yyyy-MM"));
  }

  /**
   * Gets Specs.
   * 
   * @param searchForm searchForm
   * @return {@code Specification<E>}
   */
  protected abstract Specification<E> getSpecs(@NonNull FST searchForm);

  /**
   * Gets the sort of the search form followed by the ID of the entity in ascending order.
   *
   * <p>With the item selected on the screen only, the order of the records which have the same
   *     value is not determined, so some records can be missing from all the pages
   *     or be shown on two pages. The ID is not added
   *     when the records are already sorted by it.</p>
   *
   * <p>{@link #getListFormCommon} uses it. Use it also when you get the records without paging
   *     (like CSV output) to make their order the same as the one on the screen.</p>
   *
   * <p>The entity needs to have a single {@code @Id} attribute (surrogate key strategy).
   *     Its name doesn't have to be {@code id}. Composite primary keys are not supported.</p>
   *
   * @param searchForm searchForm
   * @return the sort which determines the order of all the records
   */
  protected Sort getSortWithId(@NonNull FST searchForm) {
    Sort sort = searchForm.getPageRequest().getSort();
    String idName = getIdName();

    return sort.getOrderFor(idName) == null ? sort.and(Sort.by(idName)) : sort;
  }

  /** Gets the name of the ID attribute of {@code E}. */
  private String getIdName() {
    Class<?> entityClass = ResolvableType.forClass(getClass())
        .as(SplibSearchListJpaService.class).getGeneric(2).resolve();
    if (entityClass == null) {
      throw new IllegalStateException("The entity class cannot be determined from "
          + getClass().getName() + ". Specify it to the type parameter 'E' of "
          + SplibSearchListJpaService.class.getSimpleName() + ".");
    }

    EntityType<?> entityType =
        Objects.requireNonNull(em).getMetamodel().entity(entityClass);
    return entityType.getId(entityType.getIdType().getJavaType()).getName();
  }

  /**
   * Gets Page.
   *
   * <p>The records are sorted by {@link #getSortWithId}.</p>
   * 
   * @param searchForm searchForm
   * @param repository repository
   * @return {@code Page<E>}
   */
  protected Page<E> getListFormCommon(@NonNull FST searchForm,
      JpaSpecificationExecutor<E> repository) {
    Specification<E> specs = getSpecs(searchForm);

    // Get the total count of records matching the search conditions, and adjust the page.
    searchForm.setNumberOfRecordsAndAdjustCurrentPageNumger(repository.count(specs));

    // Fetch only the records for the specified page.
    PageRequest pageRequest = searchForm.getPageRequest().withSort(getSortWithId(searchForm));
    return repository.findAll(specs, pageRequest);
  }
}
