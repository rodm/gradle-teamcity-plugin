/*
 * Copyright 2020 Rod MacKenzie
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.github.rodm.teamcity.internal;

import com.github.rodm.teamcity.ValidationMode;
import com.github.rodm.teamcity.tasks.ValidatePlugin;
import groovy.util.Node;
import groovy.xml.XmlParser;
import org.gradle.api.GradleException;
import org.xml.sax.SAXException;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarInputStream;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static com.github.rodm.teamcity.ValidationMode.IGNORE;

public class PluginDefinitionValidationAction implements ValidationAction {

    private static final String NO_BEAN_CLASS_WARNING_MESSAGE = "%s: Plugin definition file %s defines a bean but the implementation class '%s' was not found in the jar.";
    private static final String NO_BEAN_CLASS_ATTRIBUTE_WARNING_MESSAGE = "%s: Plugin definition file %s defines a bean but the class attribute is missing.";
    private static final String NO_BEAN_CLASSES_WARNING_MESSAGE = "%s: Plugin definition file %s contains no beans.";
    private static final String NO_BEAN_CLASSES_NON_PARSED_WARNING_MESSAGE = "%s: Failed to parse plugin definition file %s: %s";
    private static final String NO_DEFINITION_WARNING_MESSAGE = "%s: No valid plugin definition files were found in META-INF";

    private final ValidationMode mode;
    private final String jarPath;
    private final String definitionPattern;
    private final List<String> problems = new ArrayList<>();

    public PluginDefinitionValidationAction(String path, String pattern) {
        this.jarPath = requireNonEmpty(path) + "/";
        this.definitionPattern = pattern;
        this.mode = ValidationMode.WARN;
    }

    private String requireNonEmpty(String path) {
        Objects.requireNonNull(path);
        if (path.isEmpty()) {
            throw new IllegalArgumentException("Path cannot be empty");
        }
        return path;
    }

    @Override
    public void execute(ValidatePlugin task) {
        if (mode.equals(IGNORE)) {
            return;
        }

        File file = task.getInputFile().get().getAsFile();
        Set<String> classes = getClasses(file);
        List<PluginDefinition> definitions = getDefinitions(file);
        if (definitions.isEmpty()) {
            report(String.format(NO_DEFINITION_WARNING_MESSAGE, task.getPath()));
        } else {
            definitions.forEach(definition -> validateDefinition(definition, classes, task.getPath()));
        }
        if (!problems.isEmpty()) {
            task.getProblems().addAll(problems);
        }
    }

    private Set<String> getClasses(File plugin) {
        try (ZipFile zipFile = new ZipFile(plugin)) {
            return zipFile.stream()
                .filter(entry -> matchesJar(entry.getName()))
                .flatMap(entry -> collectClasses(zipFile, entry).stream())
                .collect(Collectors.toSet());
        }
        catch (IOException e) {
            throw new GradleException("Failure reading plugin archive", e);
        }
    }

    private Set<String> collectClasses(ZipFile file, ZipEntry entry) {
        Set<String> cls = new HashSet<>();
        try (JarInputStream jis = new JarInputStream(file.getInputStream(entry))) {
            JarEntry jarEntry = jis.getNextJarEntry();
            while (jarEntry != null) {
                if (jarEntry.getName().endsWith(".class")) {
                    cls.add(jarEntry.getName());
                }
                jarEntry = jis.getNextJarEntry();
            }
        }
        catch (IOException e) {
            throw new GradleException("Failure reading jar file: " + entry.getName());
        }
        return cls;
    }

    private List<PluginDefinition> getDefinitions(File plugin) {
        try (ZipFile zipFile = new ZipFile(plugin)) {
            return zipFile.stream()
                .filter(entry -> matchesJar(entry.getName()))
                .flatMap(entry -> collectDefinitions(zipFile, entry).stream())
                .collect(Collectors.toList());
        }
        catch (IOException e) {
            throw new GradleException("Failure reading plugin archive", e);
        }
    }

    private boolean matchesJar(String name) {
        return name.startsWith(jarPath) && name.endsWith(".jar");
    }

    private List<PluginDefinition> collectDefinitions(ZipFile file, ZipEntry entry) {
        List<PluginDefinition> definitions = new ArrayList<>();
        try (JarInputStream jis = new JarInputStream(file.getInputStream(entry))) {
            JarEntry jarEntry = jis.getNextJarEntry();
            while (jarEntry != null) {
                if (jarEntry.getName().matches(definitionPattern)) {
                    String sourceName = extractName(entry.getName());
                    String definitionName = jarEntry.getName().substring("META-INF/".length());
                    List<PluginBean> beans = getBeans(jis, false);
                    PluginDefinition definition = new PluginDefinition(sourceName, definitionName, beans);
                    definitions.add(definition);
                }
                jarEntry = jis.getNextJarEntry();
            }
        }
        catch (IOException e) {
            throw new GradleException("Failure reading jar file: " + entry.getName());
        }
        return definitions;
    }

    private String extractName(String name) {
        int index = name.lastIndexOf('/');
        return index == -1 ? name : name.substring(index);
    }

    public List<PluginBean> getBeans(InputStream inputStream, boolean offline) throws IOException {
        XmlParser parser = ValidationSupport.createXmlParser(offline);
        try {
            String contents = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))
                .lines()
                .collect(Collectors.joining("\n"));
            Node beans = parser.parse(new StringReader(contents));
            return ((List<Node>) beans.get("bean")).stream()
                .map(this::createPluginBean)
                .collect(Collectors.toList());
        }
        catch (SAXException e) {
            throw new GradleException("Failure parsing bean definition file", e);
        }
    }

    private PluginBean createPluginBean(Node node) {
        return new PluginBean((String) node.attribute("id"), (String) node.attribute("class"));
    }

    private void validateDefinition(PluginDefinition definition, Set<String> classes, String taskPath) {
        List<PluginBean> beans;
        try {
            beans = definition.getBeans();
        }
        catch (IOException e) {
            report(String.format(NO_BEAN_CLASSES_NON_PARSED_WARNING_MESSAGE, taskPath, definition.getName(), e.getMessage()), e);
            return;
        }

        if (beans.isEmpty()) {
            report(String.format(NO_BEAN_CLASSES_WARNING_MESSAGE, taskPath, definition.getName()));
        } else {
            for (PluginBean bean : beans) {
                String className = bean.getClassName();
                if (className == null) {
                    report(String.format(NO_BEAN_CLASS_ATTRIBUTE_WARNING_MESSAGE, taskPath, definition.getName()));
                } else {
                    String fqcn = className.replace(".", "/") + ".class";
                    if (!classes.contains(fqcn)) {
                        report(String.format(NO_BEAN_CLASS_WARNING_MESSAGE, taskPath, definition.getName(), className));
                    }
                }
            }
        }
    }

    private void report(String message, Object... objects) {
        problems.add(message);
    }
}
