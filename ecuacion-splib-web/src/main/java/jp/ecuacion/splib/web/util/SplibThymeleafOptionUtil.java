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
package jp.ecuacion.splib.web.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import jp.ecuacion.lib.core.logging.DetailLogger;
import jp.ecuacion.lib.core.util.StringUtil;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Analyzes options specified with html components.
 * 
 * <p>It's called from thymeleaf.<br>
 *     Options are in the format of csv and able to receive multiple optional attributes.
 *     It's written like 'readonly,required'.<br>
 *     It also receives key value parameter like 'readonly,id=deptName,required'.</p>
 */
@Component("optUtil")
public class SplibThymeleafOptionUtil {

  private DetailLogger detailLog = new DetailLogger(this);

  /**
   * Constructs a new instance.
   */
  public SplibThymeleafOptionUtil() {}

  /**
   * Creates Map from option csv.
   * 
   * <p>When duplicated keys exist, the result differs by the value of {@code allowsDuplicate}.</p>
   * 
   * <ul>
   * <li>When allowsDuplicateKey == false : maximum number of elements in the value list is one.<br>
   *     when a key is duplicated (like key1 in 'key1=a,key2,key1=b'), 
   *     former one is overrided and ignored and the latter one adopted 
   *     (in the example above, key1=a is ignored and key1=b is adopted).</li>
   * <li>When allowsDuplicateKey == true  : all the values are put into the value array.<br>
   *     If option is like 'key1=a,key2,key1=b,key1=a',
   *     then the value for key1 is {@code {'a', 'b', 'a')}}</li>
   * </ul>
   */
  @SuppressWarnings("null")
  private Map<String, List<String>> optionMap(@Nullable String optionCsv,
      @Nullable String duplicationCheckKey) {

    Map<String, List<String>> rtnMap = new HashMap<>();

    // Finish when optionCsv is empty.
    if (optionCsv == null || optionCsv.isEmpty()) {
      return rtnMap;
    }

    List<String> options = splitOptionCsv(optionCsv);
    for (String option : options) {
      // key and value are declared per option so that an option without "=" (like "required")
      // does not take over the value of the previous option.
      String key;
      String value = null;
      if (option.contains("=")) {
        key = StringUtils.trim(option.substring(0, option.indexOf("=")));
        value = StringUtils.trim(option.substring(option.indexOf("=") + 1));

      } else {
        key = StringUtils.trim(option);
      }

      // Ignore empty key because it happens and it's not bad.
      // (It happens when you set an option conditionally like:
      // options = 'a=b,' + (c == null ? '' : 'c=d')
      if (key.isEmpty()) {
        continue;
      }

      // Change key string to lowercase to ignore case mistakes.
      String lowerCaseKey = key.toLowerCase(Locale.ROOT);

      if (!rtnMap.containsKey(lowerCaseKey)) {
        rtnMap.put(lowerCaseKey, new ArrayList<>());
      }

      // if the key already exists in the map and allowsDuplicateKey == false,
      // the value is updated and output log.
      if (!rtnMap.get(lowerCaseKey).isEmpty() && duplicationCheckKey != null
          && duplicationCheckKey.toLowerCase(Locale.ROOT).equals(lowerCaseKey)) {
        rtnMap.get(lowerCaseKey).clear();
        detailLog.warn("html key is dupliicated in options. Duplicated key: " + key);
      }

      rtnMap.get(lowerCaseKey).add(value);
    }

    return rtnMap;
  }

  /**
   * Obtains map without checking duplication of keys.
   */
  private Map<String, List<String>> optionMap(@Nullable String optionCsv) {
    return optionMap(optionCsv, null);
  }

  /**
   * Splits an option csv string on unescaped ",", unescaping each segment as it goes.
   *
   * <p>A "\" preceding any character (not just ",") is treated as escaping that character, i.e.
   *     it's dropped and the following character is kept as-is. This only protects a value
   *     against the "," split done here; it says nothing about the later "|" split done by
   *     {@link #getElementFromPsvNullable(String, int)} to read a single option's pipe-separated
   *     value; an escaped value must not itself need to survive a "|" split too.</p>
   *
   * <p>To embed a value that might contain "," (e.g. the "," joined {@code ids}/{@code
   *     optimisticLockVersions} snapshot on {@code SplibRecord}) as part of an option's value,
   *     escape it in the template with {@code ${#strings.replace(#strings.replace(rawValue, '\',
   *     '\\'), ',', '\,')}} rather than a Java-side helper method: templates that assemble an
   *     option csv are often themselves rendered as fragment parameters (e.g. inside a {@code
   *     th:replace="~{ :: someFragment(...)}"}), which Spring/Thymeleaf evaluates in a
   *     "restricted" SpEL mode that rejects {@code @bean.method(...)} references outright -
   *     Thymeleaf's own {@code #}-prefixed expression utility objects (like {@code #strings}) are
   *     exempted from that restriction, so only those are safe to use here.</p>
   */
  private List<String> splitOptionCsv(String optionCsv) {
    List<String> result = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean escaping = false;

    for (int i = 0; i < optionCsv.length(); i++) {
      char c = optionCsv.charAt(i);

      if (escaping) {
        current.append(c);
        escaping = false;

      } else if (c == '\\') {
        escaping = true;

      } else if (c == ',') {
        result.add(current.toString());
        current.setLength(0);

      } else {
        current.append(c);
      }
    }
    result.add(current.toString());

    return result;
  }

  /**
   * Returns if specified key exists in options.
   */
  public boolean hasKey(@Nullable String options, String key) {
    return optionMap(options).containsKey(key.toLowerCase(Locale.ROOT));
  }

  /**
   * Returns value obtained from the key.
   * 
   * @param options options
   * @param key key
   * @return value
   */
  public @Nullable String getValue(@Nullable String options, String key) {
    String lowerCaseKey = key.toLowerCase(Locale.ROOT);
    Map<String, List<String>> map = optionMap(options, key);

    return map.containsKey(lowerCaseKey) ? Objects.requireNonNull(map.get(lowerCaseKey)).get(0)
        : null;
  }

  /**
   * Returns value obtained from the key, or defaultValue 
   * when the key does not exist in the properties file.
   * 
   * @param options options
   * @param key key
   * @param defaultValue defaultValue
   * @return value
   */
  public String getValueOrElse(@Nullable String options, String key, String defaultValue) {
    if (hasKey(options, key)) {
      return java.util.Objects.requireNonNull(getValue(options, key));

    } else {
      return defaultValue;
    }
  }

  /**
   * Returns values obtained from the key as an array.
   * 
   * <p>When you want to give multiple options of the same key 
   *     (like add 2 classes to an element), you are supposed to set 2 key-value pairs,
   *     like 'classappend=class1,classapeend=class2'.
   *     In this case getValues(options, 'classappend') return {'class1', 'class2'}.</p>
   * 
   * @param options options
   * @param key key
   * @return value
   */
  public String[] getValues(@Nullable String options, String key) {
    String lowerCaseKey = key.toLowerCase(Locale.ROOT);
    Map<String, List<String>> map = optionMap(options);

    if (map.containsKey(lowerCaseKey)) {
      List<String> list = Objects.requireNonNull(map.get(lowerCaseKey));
      return list.toArray(new String[list.size()]);

    } else {
      return new String[] {};
    }
  }

  /**
   * Returns values in space separated format. It's supposed to be used for class attributes.
   */
  public String getValuesInSpaceSeparetedFormat(@Nullable String options, String key) {
    return StringUtil.getSeparatedValuesString(getValues(options, key), " ");
  }

  /**
   * Escapes single quotes in the options string for use in SpEL string literals.
   *
   * <p>In SpEL, a single quote inside a string literal must be escaped by doubling it
   *     (i.e., {@code '} becomes {@code ''}). Use this method before embedding an options
   *     value via {@code __...__} preprocessing inside a SpEL single-quoted string literal,
   *     to prevent syntax errors when the options value contains a single quote.</p>
   *
   * @param options options string
   * @return SpEL-safe options string
   */
  public String escapeForSpel(@Nullable String options) {
    return options == null ? "" : options.replace("'", "''");
  }

  @SuppressWarnings("null")
  private @Nullable String getElementFromPsvNullable(@Nullable String option, int psvIndex) {

    if (StringUtils.isEmpty(option)) {
      return null;

    } else if (option.split("\\|", -1).length <= psvIndex) {
      return null;

    } else {
      String value = option.split("\\|", -1)[psvIndex];
      // if the value is "null", return null.
      return "null".equals(value) ? null : value;
    }
  }

  /**
   * Obtains an element string 
   *     from designated ordinal number of pipe separated values (psv) format string
   *     from designated index of multiple option values.
   * 
   * <p>For example, option: 'attr' is used for th:attr to add attribute dynamically to the tag.<br>
   *     'attr' needs to have its key and value, so option format becomes 'attr=key1|value1'.<br>
   *     (when a single option needs to have multiple different meaning string like key and value, 
   *      option should be pipe separated format. <br>
   *      When you want to list multiple strings of same meaning set xxx=yyy multiple times
   *      (like 'classappend=mt-3,classappend=mb-3'))</p>
   */
  public @Nullable String getElementFromPsv(@Nullable String options, String key, int psvIndex) {
    @Nullable
    String option = getValue(options, key);
    return getElementFromPsvNullable(option, psvIndex);
  }

  /**
   * Returns getElementFromPsv or else.
   */
  public String getElementFromPsvOrElse(@Nullable String options, String key, int psvIndex,
      String defaultValue) {
    String element = getElementFromPsv(options, key, psvIndex);
    return element == null ? defaultValue : element;
  }

  /**
   * Obtains an element from an array of psv strings.
   */
  public @Nullable String getElementFromValuesOfPsv(@Nullable String options, String key,
      int arrayIndex, int psvIndex) {
    String[] array = getValues(options, key);
    if (array.length <= arrayIndex) {
      return null;

    } else {
      return getElementFromPsvNullable(array[arrayIndex], psvIndex);
    }
  }

  /**
   * Obtains an element from an array of psv strings or else.
   */
  public String getElementFromValuesOfPsvOrElse(@Nullable String options, String key,
      int arrayIndex, int psvIndex, String defaultValue) {
    String element = getElementFromValuesOfPsv(options, key, arrayIndex, psvIndex);
    return element == null ? defaultValue : element;
  }
}
