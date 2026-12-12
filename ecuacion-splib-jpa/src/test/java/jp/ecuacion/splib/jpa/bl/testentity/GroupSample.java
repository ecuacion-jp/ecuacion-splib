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

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jp.ecuacion.splib.jpa.entity.SplibEntity;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;
import org.hibernate.type.descriptor.java.LongJavaType;

/**
 * An entity with the group filter, whose ID attribute is not named {@code id}.
 */
@Entity
@FilterDef(name = "groupFilter",
    parameters = @ParamDef(name = "groupId", type = LongJavaType.class),
    defaultCondition = "GROUP_ID = :groupId")
@Filter(name = "groupFilter")
public class GroupSample extends SplibEntity {

  @Id
  private Long sampleId;

  private Long groupId;

  private Long version;

  /** Constructs a new instance. */
  public GroupSample() {}

  /** Constructs a new instance. */
  public GroupSample(Long sampleId, Long groupId, Long version) {
    this.sampleId = sampleId;
    this.groupId = groupId;
    this.version = version;
  }

  /** Returns the ID. */
  public Long getSampleId() {
    return sampleId;
  }

  /** Returns the group ID. */
  public Long getGroupId() {
    return groupId;
  }

  /** Returns the version. */
  public Long getVersion() {
    return version;
  }

  @Override
  public void preInsert() {}

  @Override
  public void preUpdate() {}
}
