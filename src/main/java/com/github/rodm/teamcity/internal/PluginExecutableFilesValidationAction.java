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

import com.github.rodm.teamcity.tasks.ValidatePlugin;
import groovy.util.Node;
import groovy.xml.XmlParser;
import org.gradle.api.GradleException;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class PluginExecutableFilesValidationAction implements ValidationAction {

    private static final String MISSING_EXECUTABLE_FILE_WARNING = "Executable file %s is missing.";

    @Override
    public void execute(ValidatePlugin task) {
        List<String> files = getFiles(task);
        List<String> executableFiles = getExecutableFiles(task);
        for (String executableFile : executableFiles) {
            if (!files.contains(executableFile)) {
                task.getProblems().add(String.format(MISSING_EXECUTABLE_FILE_WARNING, executableFile));
            }
        }
    }

    public static List<String> getFiles(ValidatePlugin task) {
        try (ZipFile pluginFile = new ZipFile(task.getInputFile().get().getAsFile())) {
            return pluginFile.stream()
                .map(ZipEntry::getName)
                .collect(Collectors.toList());
        }
        catch (IOException e) {
            throw new GradleException("Failure parsing descriptor", e);
        }
    }

    public static List<String> getExecutableFiles(ValidatePlugin task) {
        try (ZipFile pluginFile = new ZipFile(task.getInputFile().get().getAsFile())) {
            ZipEntry descriptorEntry = pluginFile.getEntry("teamcity-plugin.xml");
            if (descriptorEntry == null) {
                return new ArrayList<>();
            }
            try (Reader reader = new InputStreamReader(pluginFile.getInputStream(descriptorEntry))) {
                XmlParser parser = ValidationSupport.createXmlParser();
                Node descriptor = parser.parse(reader);
                List<Node> nodes = descriptor.breadthFirst();
                return nodes.stream()
                    .filter(node -> node.name().equals("include"))
                    .map(node -> (String) node.attribute("name"))
                    .collect(Collectors.toList());
            }
        }
        catch (IOException | SAXException e) {
            throw new GradleException("Failure parsing descriptor", e);
        }
    }
}
