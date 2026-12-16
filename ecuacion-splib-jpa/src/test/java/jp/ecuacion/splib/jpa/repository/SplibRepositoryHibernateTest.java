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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.function.BiConsumer;
import jp.ecuacion.splib.jpa.bl.testentity.GroupSample;
import jp.ecuacion.splib.jpa.bl.testentity.GroupSampleRepository;
import org.hibernate.Session;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaObjectRetrievalFailureException;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tests that the methods by ID of {@link SplibRepository} are restricted by Hibernate filters,
 *     though the repository doesn't redefine them, with Hibernate on an in-memory H2 database.
 */
@DisplayName("SplibRepository: methods by ID restricted by Hibernate filters")
class SplibRepositoryHibernateTest {

  @Configuration
  @EntityScan(basePackageClasses = GroupSample.class)
  @EnableJpaRepositories(basePackageClasses = GroupSampleRepository.class)
  static class AppConfig {
  }

  private final ApplicationContextRunner runner = new ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
          HibernateJpaAutoConfiguration.class))
      .withUserConfiguration(AppConfig.class)
      .withPropertyValues("spring.datasource.generate-unique-name=true");

  /**
   * Runs the test in a transaction with the group filter enabled for group 1.
   *     Record 1 is in group 1, and record 2 is in group 2.
   */
  private void withGroupFilter(BiConsumer<EntityManager, GroupSampleRepository> test) {
    runner.run(context -> {
      EntityManager em = SharedEntityManagerCreator
          .createSharedEntityManager(context.getBean(EntityManagerFactory.class));
      GroupSampleRepository repo = context.getBean(GroupSampleRepository.class);

      new TransactionTemplate(context.getBean(PlatformTransactionManager.class))
          .executeWithoutResult(status -> {
            em.persist(new GroupSample(1L, 1L, 5L));
            em.persist(new GroupSample(2L, 2L, 5L));
            em.flush();
            em.clear();

            em.unwrap(Session.class).enableFilter("groupFilter").setParameter("groupId", 1L);
            test.accept(em, repo);
            status.setRollbackOnly();
          });
    });
  }

  /** Returns whether the record exists, ignoring the filter. */
  private boolean existsIgnoringFilter(EntityManager em, Long id) {
    em.flush();
    em.clear();
    return em.find(GroupSample.class, id) != null;
  }

  @Test
  @DisplayName("findById: the standard one (EntityManager.find) ignores the filter")
  void findByIdStandardIgnoresFilter() {
    withGroupFilter((em, repo) -> assertThat(existsIgnoringFilter(em, 2L)).isTrue());
  }

  @Test
  @DisplayName("findById: returns the record in the group only")
  void findById() {
    withGroupFilter((em, repo) -> {
      assertThat(repo.findById(1L)).isPresent();
      assertThat(repo.findById(2L)).isEmpty();
    });
  }

  @Test
  @DisplayName("deleteById: deletes the record in the group, "
      + "and does nothing to the record of another group")
  void deleteById() {
    withGroupFilter((em, repo) -> {
      repo.deleteById(1L);
      repo.deleteById(2L);

      assertThat(existsIgnoringFilter(em, 1L)).isFalse();
      assertThat(existsIgnoringFilter(em, 2L)).isTrue();
    });
  }

  @Test
  @DisplayName("deleteAllById: deletes the records in the group only")
  void deleteAllById() {
    withGroupFilter((em, repo) -> {
      repo.deleteAllById(List.of(1L, 2L));

      assertThat(existsIgnoringFilter(em, 1L)).isFalse();
      assertThat(existsIgnoringFilter(em, 2L)).isTrue();
    });
  }

  @Test
  @DisplayName("getReferenceById: returns the record in the group, "
      + "and throws an exception for the record of another group")
  void getReferenceById() {
    withGroupFilter((em, repo) -> {
      assertThat(repo.getReferenceById(1L).getSampleId()).isEqualTo(1L);
      assertThatThrownBy(() -> repo.getReferenceById(2L))
          .isInstanceOf(JpaObjectRetrievalFailureException.class);
    });
  }

  @SuppressWarnings("deprecation")
  @Test
  @DisplayName("getById / getOne: throw an exception for the record of another group")
  void getByIdAndGetOne() {
    withGroupFilter((em, repo) -> {
      assertThat(repo.getById(1L).getSampleId()).isEqualTo(1L);
      assertThatThrownBy(() -> repo.getById(2L))
          .isInstanceOf(JpaObjectRetrievalFailureException.class);
      assertThatThrownBy(() -> repo.getOne(2L))
          .isInstanceOf(JpaObjectRetrievalFailureException.class);
    });
  }

  @Test
  @DisplayName("existsById / findAllById (not redefined): restricted by the filter as standard")
  void existsByIdAndFindAllById() {
    withGroupFilter((em, repo) -> {
      assertThat(repo.existsById(1L)).isTrue();
      assertThat(repo.existsById(2L)).isFalse();
      assertThat(repo.findAllById(List.of(1L, 2L))).extracting(GroupSample::getSampleId)
          .containsExactly(1L);
    });
  }

  @Test
  @DisplayName("deleteAllByIdInBatch (not redefined): "
      + "restricted by the filter as standard (JPQL bulk delete)")
  void deleteAllByIdInBatch() {
    withGroupFilter((em, repo) -> {
      repo.deleteAllByIdInBatch(List.of(1L, 2L));

      assertThat(existsIgnoringFilter(em, 1L)).isFalse();
      assertThat(existsIgnoringFilter(em, 2L)).isTrue();
    });
  }
}
