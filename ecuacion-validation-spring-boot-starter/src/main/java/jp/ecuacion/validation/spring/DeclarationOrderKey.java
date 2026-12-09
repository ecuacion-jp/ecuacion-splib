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
package jp.ecuacion.validation.spring;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import jp.ecuacion.lib.core.util.ReflectionUtil;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Is the key to sort errors by {@link ErrorOrder#DECLARATION}.
 *
 * <p>A property path is converted to a list of tokens, one or two for each level:
 *     the position of the property among the fields of the class of the value at that level
 *     ({@link Integer#MAX_VALUE} when it's not a field), followed by the index ({@link Integer})
 *     or the key ({@link String}) when the level has {@code [...]}.
 *     The keys are compared token by token; an {@link Integer} comes before a {@link String},
 *     and a key which is a prefix of another comes first.</p>
 */
final class DeclarationOrderKey implements Comparable<DeclarationOrderKey> {

  /** Caches the names of the instance fields of each class. */
  private static final Map<Class<?>, List<@NonNull String>> FIELD_NAMES =
      new ConcurrentHashMap<>();

  private final List<@NonNull Object> tokens;

  private DeclarationOrderKey(List<@NonNull Object> tokens) {
    this.tokens = tokens;
  }

  /**
   * Creates the key of a property path, or returns {@code null} if it cannot be created.
   *
   * <p>Sorting must never prevent the errors from being registered, so any failure
   *     (like an exception thrown by {@code toString()} of a key of a map in the application,
   *     or a class which cannot be loaded) results in {@code null}, which places the error
   *     after the others.</p>
   *
   * @param rootBean the bean the property path starts from
   * @param propertyPath the property path like {@code address.zipCode} or {@code rooms[0].type}
   * @return the key, or {@code null}
   */
  static @Nullable DeclarationOrderKey ofOrNull(Object rootBean, String propertyPath) {
    try {
      return of(rootBean, propertyPath);
    } catch (RuntimeException | LinkageError ex) {
      return null;
    }
  }

  private static DeclarationOrderKey of(Object rootBean, String propertyPath) {
    List<@NonNull Object> tokens = new ArrayList<>();
    @Nullable Object current = rootBean;
    for (Segment segment : Segment.parse(propertyPath)) {
      @Nullable Object next = null;
      if (current == null) {
        tokens.add(Integer.MAX_VALUE);
      } else {
        int position = fieldNames(current.getClass()).indexOf(segment.name());
        tokens.add(position < 0 ? Integer.MAX_VALUE : position);
        next = getValue(current, segment.name());
      }

      String index = segment.index();
      if (index != null) {
        if (index.matches("\\d{1,9}")) {
          int i = Integer.parseInt(index);
          tokens.add(i);
          next = getElement(next, i);
        } else {
          tokens.add(index);
          next = getMapValue(next, index);
        }
      }
      current = next;
    }
    return new DeclarationOrderKey(List.copyOf(tokens));
  }

  /** Returns the names of the instance fields of a class, those of its superclasses first. */
  private static List<@NonNull String> fieldNames(Class<?> cls) {
    return Objects.requireNonNull(FIELD_NAMES.computeIfAbsent(cls, c -> {
      List<Class<?>> hierarchy = new ArrayList<>();
      for (Class<?> h = c; h != null && h != Object.class; h = h.getSuperclass()) {
        hierarchy.add(h);
      }
      Collections.reverse(hierarchy);

      List<@NonNull String> names = new ArrayList<>();
      for (Class<?> h : hierarchy) {
        for (Field field : h.getDeclaredFields()) {
          if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
            names.add(field.getName());
          }
        }
      }
      return List.copyOf(names);
    }));
  }

  private static @Nullable Object getValue(Object bean, String propertyName) {
    try {
      return ReflectionUtil.getBeanProperty(bean.getClass(), propertyName).getValue(bean);
    } catch (RuntimeException ex) {
      // The order is decided as far as the path can be followed.
      return null;
    }
  }

  private static @Nullable Object getElement(@Nullable Object container, int index) {
    if (container instanceof List<?> list) {
      return index < list.size() ? list.get(index) : null;
    }
    if (container != null && container.getClass().isArray()) {
      return index < Array.getLength(container) ? Array.get(container, index) : null;
    }
    if (container instanceof Iterable<?> iterable) {
      int i = 0;
      for (Object element : iterable) {
        if (i++ == index) {
          return element;
        }
      }
    }
    return null;
  }

  private static @Nullable Object getMapValue(@Nullable Object container, String key) {
    if (container instanceof Map<?, ?> map) {
      for (Map.Entry<?, ?> entry : map.entrySet()) {
        if (key.equals(String.valueOf(entry.getKey()))) {
          return entry.getValue();
        }
      }
    }
    return null;
  }

  @Override
  public int compareTo(DeclarationOrderKey other) {
    int size = Math.min(tokens.size(), other.tokens.size());
    for (int i = 0; i < size; i++) {
      int result = compareTokens(tokens.get(i), other.tokens.get(i));
      if (result != 0) {
        return result;
      }
    }
    return Integer.compare(tokens.size(), other.tokens.size());
  }

  private static int compareTokens(Object token1, Object token2) {
    if (token1 instanceof Integer i1 && token2 instanceof Integer i2) {
      return Integer.compare(i1, i2);
    }
    if (token1 instanceof String s1 && token2 instanceof String s2) {
      return s1.compareTo(s2);
    }
    return token1 instanceof Integer ? -1 : 1;
  }

  @Override
  public boolean equals(@Nullable Object obj) {
    return obj instanceof DeclarationOrderKey other && tokens.equals(other.tokens);
  }

  @Override
  public int hashCode() {
    return tokens.hashCode();
  }

  @Override
  public String toString() {
    return tokens.toString();
  }

  /** Is a level of a property path, like {@code rooms[0]} ({@code name} and {@code index}). */
  private record Segment(String name, @Nullable String index) {

    private static List<Segment> parse(String propertyPath) {
      List<Segment> segments = new ArrayList<>();
      int i = 0;
      while (i < propertyPath.length()) {
        int end = i;
        while (end < propertyPath.length() && propertyPath.charAt(end) != '.'
            && propertyPath.charAt(end) != '[') {
          end++;
        }
        String name = propertyPath.substring(i, end);
        String index = null;
        if (end < propertyPath.length() && propertyPath.charAt(end) == '[') {
          int close = propertyPath.indexOf(']', end);
          if (close < 0) {
            close = propertyPath.length();
          }
          index = propertyPath.substring(end + 1, close);
          end = Math.min(close + 1, propertyPath.length());
        }
        segments.add(new Segment(name, index));
        // Skips the "." after the level.
        i = end < propertyPath.length() && propertyPath.charAt(end) == '.' ? end + 1 : end;
      }
      return segments;
    }
  }
}
