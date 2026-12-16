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
package jp.ecuacion.splib.jpa.bl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.function.BiConsumer;
import jp.ecuacion.lib.core.exception.ViolationException;
import jp.ecuacion.splib.jpa.bl.testentity.GroupSample;
import jp.ecuacion.splib.jpa.bl.testentity.GroupSampleRepository;
import jp.ecuacion.splib.jpa.repository.SplibRepository;
import org.hibernate.Session;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tests {@link SplibJpaBl#findAndOptimisticLockingCheck} with Hibernate on an in-memory H2
 * database.
 */
@DisplayName("SplibJpaBl: findAndOptimisticLockingCheck with Hibernate")
class SplibJpaBlHibernateTest {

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

  private static class GroupSampleBl extends SplibJpaBl<GroupSample, Long, Long> {
    private final GroupSampleRepository repository;

    GroupSampleBl(GroupSampleRepository repository) {
      this.repository = repository;
    }

    @Override
    public SplibRepository<GroupSample, Long> getRepositoryForOptimisticLocking() {
      return repository;
    }

    @SuppressWarnings("null")
    @Override
    public @NonNull Long getVersionForOptimisticLocking(@NonNull GroupSample e) {
      return e.getVersion();
    }
  }

  /** Runs the test in a transaction with the group filter enabled for group 1. */
  private void withGroupFilter(BiConsumer<EntityManager, GroupSampleBl> test) {
    runner.run(context -> {
      EntityManager em = SharedEntityManagerCreator
          .createSharedEntityManager(context.getBean(EntityManagerFactory.class));
      GroupSampleBl bl = new GroupSampleBl(context.getBean(GroupSampleRepository.class));

      new TransactionTemplate(context.getBean(PlatformTransactionManager.class))
          .executeWithoutResult(status -> {
            em.persist(new GroupSample(1L, 1L, 5L));
            em.persist(new GroupSample(2L, 2L, 5L));
            em.flush();
            em.clear();

            em.unwrap(Session.class).enableFilter("groupFilter").setParameter("groupId", 1L);
            test.accept(em, bl);
            status.setRollbackOnly();
          });
    });
  }

  @Test
  @DisplayName("returns the record in the group, whose ID attribute is not named 'id'")
  void recordInGroup() {
    withGroupFilter((em, bl) -> assertThat(bl.findAndOptimisticLockingCheck(1L, 5L).getSampleId())
        .isEqualTo(1L));
  }

  @Test
  @DisplayName("doesn't find the record of another group even when the version matches")
  void recordOfAnotherGroup() {
    withGroupFilter((em, bl) -> assertThatThrownBy(() -> bl.findAndOptimisticLockingCheck(2L, 5L))
        .isInstanceOf(ViolationException.class));
  }

  @Test
  @DisplayName("throws the optimistic locking exception when the version differs")
  void versionDiffers() {
    withGroupFilter((em, bl) -> assertThatThrownBy(() -> bl.findAndOptimisticLockingCheck(1L, 6L))
        .isInstanceOf(ObjectOptimisticLockingFailureException.class));
  }
}
