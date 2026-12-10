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
package jp.ecuacion.splib.core.config;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Performs early {@link ConfigurableEnvironment} setup that needs to run as a Spring Boot
 * {@link EnvironmentPostProcessor} (i.e. before most of the application context is available):
 * falls back to a {@code logback-spring.xml} for logging configuration when nothing has
 * set {@code logging.config} already — checked in order at: the {@code
 * jp.ecuacion.splib.core.app-conf-dir} property (see below), {@code
 * config/logback-spring.xml}, and {@code logback-spring.xml} directly in the current
 * working directory. See {@link #addLogbackConfigFallback}.
 *
 * <p>Registering the {@code Environment} as the source of the {@code application.properties}
 * lookups of {@code PropertiesFileUtil} is done by
 * {@code EcuacionLibEnvironmentPostProcessor} of ecuacion-validation-spring-boot-starter,
 * which ecuacion-splib-core depends on.</p>
 *
 * <p>The {@code jp.ecuacion.splib.core.app-conf-dir} property is how a consuming app that
 * externalizes {@code application.properties} to a directory outside its WAR via {@code
 * spring.config.import} gets the same directory checked for a {@code logback-spring.xml} too,
 * without needing a shared, process-wide {@code -Dlogging.config}.
 * A consuming app's own bundled {@code application.properties} sets both in terms of the same
 * expression, e.g.:
 *
 * <pre>{@code
 * jp.ecuacion.splib.core.app-conf-dir=\
 *     ${jp.ecuacion.tool.your-app.app-conf-dir:${catalina.base:.}/app-conf/ecuacion-tool-your-app}
 * spring.config.import=optional:file:${jp.ecuacion.splib.core.app-conf-dir}/
 * }</pre>
 *
 * <p>Registered via the {@code org.springframework.boot.EnvironmentPostProcessor} key in
 * {@code META-INF/spring.factories} — {@code EnvironmentPostProcessor} is one of the few
 * remaining Spring Boot extension points not discovered via a {@code *.imports} file, so it
 * must go through the classic {@code spring.factories} mechanism instead.</p>
 */
public class SplibEnvironmentPostProcessor implements EnvironmentPostProcessor {

  /** The Spring Boot property that points at a custom logback configuration file. */
  private static final String LOGGING_CONFIG_PROPERTY_KEY = "logging.config";

  /**
   * The property a consuming app sets (in its own bundled {@code application.properties}) to
   * the already-resolved directory it also imports {@code application.properties} from via
   * {@code spring.config.import} — see the class-level javadoc for the expected expression.
   */
  private static final String APP_CONF_DIR_PROPERTY_KEY = "jp.ecuacion.splib.core.app-conf-dir";

  /**
   * Constructs a new instance.
   */
  public SplibEnvironmentPostProcessor() {}

  /**
   * Makes {@code config/logback-spring.xml} (or a root-level {@code logback-spring.xml}) work
   * without needing {@code -Dlogging.config} on the command line
   * (see {@link #addLogbackConfigFallback}).
   *
   * @param environment the environment to post-process
   * @param application the application to post-process
   */
  @Override
  public void postProcessEnvironment(ConfigurableEnvironment environment,
      SpringApplication application) {
    addLogbackConfigFallback(environment);
  }

  /**
   * Makes {@code config/logback-spring.xml}, or (if that is absent) {@code logback-spring.xml}
   * directly in the current working directory — in practice, the directory the executable
   * jar/war is launched from — work as a drop-in logging configuration, without requiring
   * {@code -Dlogging.config=...} on the command line.
   *
   * <p><b>Why this method exists:</b> Spring Boot auto-discovers {@code
   * config/application.properties} next to the running jar/war on its own (that discovery
   * is done by {@code ConfigDataEnvironmentPostProcessor}, a higher-priority {@link
   * EnvironmentPostProcessor} than this class, so it has already run by the time this method
   * executes). Boot does <b>not</b> do the equivalent for {@code logback-spring.xml}: unless
   * {@code logging.config} explicitly points at a file, Boot only looks on the classpath, and
   * a {@code config/} directory sitting next to the jar/war is not on the classpath. Without
   * this method, users who want to override logging would have to pass {@code
   * -Dlogging.config=file:./config/logback-spring.xml} by hand even though the equivalent
   * {@code application.properties} override needs no such flag — an inconsistency this method
   * papers over.</p>
   *
   * <p><b>How it works / why the timing is safe:</b> This class does not implement {@link
   * org.springframework.core.Ordered}, so it runs at default (lowest) precedence among {@code
   * EnvironmentPostProcessor}s, strictly after {@code ConfigDataEnvironmentPostProcessor}.
   * That means by the time this method runs, any {@code logging.config} set via a JVM system
   * property, a command-line argument, or {@code config/application.properties} /
   * {@code application.properties} has already been merged into {@code environment}, so
   * {@link ConfigurableEnvironment#containsProperty} below reliably detects it and this
   * fallback backs off. On the other hand, {@code EnvironmentPostProcessor}s as a whole run
   * on the same {@code ApplicationEnvironmentPreparedEvent} but at a higher priority than
   * {@code LoggingApplicationListener} (the listener that actually reads {@code
   * logging.config} and initializes Logback), so a property added here still arrives in time
   * to influence that initialization. In short: this method has exactly one chance to run,
   * and it is guaranteed to be after every other {@code logging.config} source and before
   * Logback itself reads it.</p>
   *
   * <p>If no explicit {@code logging.config} was found and neither {@code
   * config/logback-spring.xml} nor a root-level {@code logback-spring.xml} exists, this method
   * does nothing and Boot's normal (classpath-only) logging configuration lookup proceeds
   * unchanged.</p>
   *
   * @param environment the environment to post-process
   */
  private void addLogbackConfigFallback(ConfigurableEnvironment environment) {
    // Someone already resolved logging.config (system property, CLI arg, or an
    // application.properties, including config/application.properties) — leave it alone.
    if (environment.containsProperty(LOGGING_CONFIG_PROPERTY_KEY)) {
      return;
    }

    File logbackConfigFile = findLogbackConfigFile(environment);
    if (logbackConfigFile == null) {
      return;
    }

    Map<String, Object> fallbackProperty = new HashMap<>();
    fallbackProperty.put(LOGGING_CONFIG_PROPERTY_KEY,
        "file:" + logbackConfigFile.getAbsolutePath());
    environment.getPropertySources()
        .addLast(new MapPropertySource("splibLogbackConfigFallback", fallbackProperty));
  }

  /**
   * Looks for a {@code logback-spring.xml} to fall back to: first at {@link
   * #APP_CONF_DIR_PROPERTY_KEY} (a consuming app deployed to an existing Tomcat, externalizing
   * its config outside the WAR — see the class-level javadoc), then {@code config/} (matching
   * where {@code application.properties} is conventionally overridden when run standalone),
   * then the working directory root.
   *
   * @param environment the environment to resolve {@link #APP_CONF_DIR_PROPERTY_KEY} from
   * @return the file found, or {@code null} if none of the three locations has one
   */
  private @Nullable File findLogbackConfigFile(ConfigurableEnvironment environment) {
    String appConfDir = environment.getProperty(APP_CONF_DIR_PROPERTY_KEY);
    if (appConfDir != null && !appConfDir.isBlank()) {
      File appConfDirFile = new File(appConfDir, "logback-spring.xml");
      if (appConfDirFile.isFile()) {
        return appConfDirFile;
      }
    }

    File userDir = new File(Objects.requireNonNull(System.getProperty("user.dir")));

    File configDirFile = new File(userDir, "config/logback-spring.xml");
    if (configDirFile.isFile()) {
      return configDirFile;
    }

    File rootFile = new File(userDir, "logback-spring.xml");
    return rootFile.isFile() ? rootFile : null;
  }
}
