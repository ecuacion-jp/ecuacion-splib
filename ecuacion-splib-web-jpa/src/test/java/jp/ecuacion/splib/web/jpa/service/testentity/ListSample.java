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
import jakarta.persistence.ManyToOne;
import jp.ecuacion.splib.jpa.entity.SplibEntity;

/** An entity shown in a list, whose ID attribute is not named {@code id}. */
@Entity
public class ListSample extends SplibEntity {

  @Id
  private Long sampleId;

  private String name;

  @ManyToOne
  private ParentSample parent;

  /** Constructs a new instance. */
  public ListSample() {}

  /** Constructs a new instance. */
  public ListSample(Long sampleId, String name, ParentSample parent) {
    this.sampleId = sampleId;
    this.name = name;
    this.parent = parent;
  }

  /** Returns the ID. */
  public Long getSampleId() {
    return sampleId;
  }

  /** Returns the name. */
  public String getName() {
    return name;
  }

  /** Returns the parent. */
  public ParentSample getParent() {
    return parent;
  }

  @Override
  public void preInsert() {}

  @Override
  public void preUpdate() {}
}
