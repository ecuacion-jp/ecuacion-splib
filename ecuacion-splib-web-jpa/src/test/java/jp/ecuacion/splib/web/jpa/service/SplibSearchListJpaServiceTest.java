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

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.LongStream;
import jp.ecuacion.splib.core.record.SplibRecord;
import jp.ecuacion.splib.jpa.entity.SplibEntity;
import jp.ecuacion.splib.web.form.SplibListForm;
import jp.ecuacion.splib.web.form.SplibSearchForm;
import jp.ecuacion.splib.web.jpa.service.testentity.ListSample;
import jp.ecuacion.splib.web.jpa.service.testentity.ListSampleRepository;
import jp.ecuacion.splib.web.jpa.service.testentity.ParentSample;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tests the order of the records {@link SplibSearchListJpaService} gets, with Hibernate
 *     on an in-memory H2 database.
 */
@DisplayName("SplibSearchListJpaService")
class SplibSearchListJpaServiceTest {

  private static final int NUMBER_OF_RECORDS = 23;

  @Configuration
  @EntityScan(basePackageClasses = ListSample.class)
  @EnableJpaRepositories(basePackageClasses = ListSampleRepository.class)
  static class AppConfig {
  }

  private static class TestSearchForm extends SplibSearchForm {
    @Override
    protected String getDefaultSortItem() {
      return "name";
    }
  }

  /** Is the common parent class an application has, which leaves the entity undetermined. */
  private abstract static class AppSearchListService<E extends SplibEntity>
      extends SplibSearchListJpaService<TestSearchForm, SplibListForm<SplibRecord>, E> {
  }

  private static class TestSearchListService extends AppSearchListService<ListSample> {

    @Override
    protected Specification<ListSample> getSpecs(TestSearchForm searchForm) {
      return Specification.unrestricted();
    }

    @Override
    public void prepareForm(TestSearchForm searchForm, SplibListForm<SplibRecord> listForm,
        @Nullable UserDetails loginUser) {}

    @Override
    public void page(TestSearchForm searchForm, SplibListForm<SplibRecord> listForm,
        @Nullable UserDetails loginUser) {}

    @Override
    public void delete(SplibListForm<SplibRecord> listForm, UserDetails loginUser) {}
  }

  private final ApplicationContextRunner runner = new ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
          HibernateJpaAutoConfiguration.class))
      .withUserConfiguration(AppConfig.class)
      .withPropertyValues("spring.datasource.generate-unique-name=true");

  /**
   * Runs the test in a transaction. All the records have the same name and the same parent,
   *     and are inserted in descending order of the ID.
   */
  private void withRecords(BiConsumer<TestSearchListService, ListSampleRepository> test) {
    runner.run(context -> {
      EntityManager em = SharedEntityManagerCreator
          .createSharedEntityManager(context.getBean(EntityManagerFactory.class));
      TestSearchListService service = new TestSearchListService();
      service.em = em;

      new TransactionTemplate(context.getBean(PlatformTransactionManager.class))
          .executeWithoutResult(status -> {
            ParentSample parent = new ParentSample(1L, "parent");
            em.persist(parent);
            for (long id = NUMBER_OF_RECORDS; id >= 1; id--) {
              em.persist(new ListSample(id, "same", parent));
            }
            em.flush();
            em.clear();

            test.accept(service, context.getBean(ListSampleRepository.class));
            status.setRollbackOnly();
          });
    });
  }

  private static TestSearchForm form(String sortItem, String direction) {
    TestSearchForm form = new TestSearchForm();
    form.setSortItem(sortItem);
    form.setDirection(direction);
    return form;
  }

  @Nested
  @DisplayName("getListFormCommon")
  class GetListFormCommon {

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"name,asc", "name,desc", "parent.name,asc", "parent.name,desc"})
    @DisplayName("Records with the same value: each of them is on exactly one page, "
        + "in ascending order of the ID")
    void sameValues(String sortItem, String direction) {
      withRecords((service, repo) -> {
        TestSearchForm form = form(sortItem, direction);
        List<Long> ids = new ArrayList<>();
        int pageNumber = 0;
        Page<ListSample> page;
        do {
          form.setPage(pageNumber++);
          page = service.getListFormCommon(form, repo);
          page.forEach(e -> ids.add(e.getSampleId()));
        } while (page.hasNext());

        assertThat(pageNumber).isEqualTo(5);
        assertThat(ids).containsExactlyElementsOf(
            LongStream.rangeClosed(1, NUMBER_OF_RECORDS).boxed().toList());
      });
    }

    @Test
    @DisplayName("Sorted by the ID in descending order: the direction is kept")
    void sortedById() {
      withRecords((service, repo) -> assertThat(
          service.getListFormCommon(form("sampleId", "desc"), repo))
              .extracting(ListSample::getSampleId).containsExactly(23L, 22L, 21L, 20L, 19L));
    }
  }

  @Nested
  @DisplayName("getSortWithId")
  class GetSortWithId {

    @Test
    @DisplayName("Sorted by another item: the ID is added at the end in ascending order")
    void anotherItem() {
      withRecords((service, repo) -> assertThat(service.getSortWithId(form("name", "desc")))
          .containsExactly(Sort.Order.desc("name"), Sort.Order.asc("sampleId")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"asc", "desc"})
    @DisplayName("Sorted by the ID: the ID is not added again")
    void id(String direction) {
      withRecords((service, repo) -> assertThat(service.getSortWithId(form("sampleId", direction)))
          .containsExactly(new Sort.Order(Sort.Direction.fromString(direction), "sampleId")));
    }
  }
}
