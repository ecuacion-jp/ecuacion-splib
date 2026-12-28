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
package jp.ecuacion.splib.web.jpa.service.testentity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jp.ecuacion.splib.jpa.entity.SplibEntity;

/** An entity referred to by {@link ListSample}. */
@Entity
public class ParentSample extends SplibEntity {

  @Id
  private Long parentId;

  private String name;

  /** Constructs a new instance. */
  public ParentSample() {}

  /** Constructs a new instance. */
  public ParentSample(Long parentId, String name) {
    this.parentId = parentId;
    this.name = name;
  }

  /** Returns the ID. */
  public Long getParentId() {
    return parentId;
  }

  /** Returns the name. */
  public String getName() {
    return name;
  }

  @Override
  public void preInsert() {}

  @Override
  public void preUpdate() {}
}
