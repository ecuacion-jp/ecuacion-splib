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
package jp.ecuacion.splib.jpa.bl.testentity;

import java.util.Optional;
import jp.ecuacion.splib.jpa.repository.SplibRepository;
import org.jspecify.annotations.NonNull;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * A repository which doesn't redefine {@code findById} with JPQL, unlike the ones
 * code-generator generates.
 */
public interface GroupSampleRepository extends SplibRepository<GroupSample, Long> {

  @Override
  @Query(nativeQuery = true, value = "select * from GROUP_SAMPLE where 1 = 2")
  @NonNull Optional<GroupSample> findByIdAndSoftDeleteFieldTrueFromAllGroups(
      @Param("entity") @NonNull GroupSample entity);

  @Override
  @Query(nativeQuery = true, value = "select * from GROUP_SAMPLE where 1 = 2")
  @NonNull Optional<GroupSample> findByNaturalKeyAndSoftDeleteFieldTrueFromAllGroups(
      @Param("entity") @NonNull GroupSample entity);

  @Override
  @Modifying
  @Query(nativeQuery = true, value = "delete from GROUP_SAMPLE where 1 = 2")
  void deleteByIdAndSoftDeleteFieldTrueFromAllGroups(@Param("entity") @NonNull GroupSample entity);
}
