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
import groovy.namespace.QName;
import groovy.util.NodeList;
import groovy.util.Node;
import groovy.xml.XmlParser;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class PluginDescriptorContentsValidationAction implements ValidationAction {

    private static final String EMPTY_VALUE_WARNING_MESSAGE = "Plugin descriptor value for %s must not be empty.";

    private final List<String> problems = new ArrayList<>();

    @Override
    public void execute(ValidatePlugin task) {
        Node descriptor = getDescriptorNode(task);
        if (descriptor != null) {
            NodeList info = descriptor.getAt(QName.valueOf("info"));
            checkNotEmpty(info, "name", "name");
            checkNotEmpty(info, "display-name", "display name");
            checkNotEmpty(info, "version", "version");
            checkNotEmpty(info, "description", "description");

            NodeList vendor = info.getAt("vendor");
            checkNotEmpty(vendor, "name", "vendor name");
            checkNotEmpty(vendor, "url", "vendor url");
        }
        if (!problems.isEmpty()) {
            task.getProblems().addAll(problems);
        }
    }

    private void checkNotEmpty(NodeList nodeList, String name, String description) {
        NodeList property = nodeList.getAt(name);
        if (property.text().trim().isEmpty()) {
            problems.add(String.format(EMPTY_VALUE_WARNING_MESSAGE, description));
        }
    }

    private Node getDescriptorNode(ValidatePlugin task) {
        try (ZipFile pluginFile = new ZipFile(task.getInputFile().get().getAsFile())) {
            ZipEntry descriptorEntry = pluginFile.getEntry("teamcity-plugin.xml");
            if (descriptorEntry == null) {
                return null;
            }
            try (Reader reader = new InputStreamReader(pluginFile.getInputStream(descriptorEntry))) {
                XmlParser parser = ValidationSupport.createXmlParser();
                return parser.parse(reader);
            }
        }
        catch (IOException | SAXException e) {
            problems.add("Error reading plugin descriptor: " + e.getMessage());
            return null;
        }
    }
}
