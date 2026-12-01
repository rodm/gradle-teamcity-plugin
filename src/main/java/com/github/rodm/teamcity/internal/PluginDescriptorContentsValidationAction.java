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

            NodeList name = info.getAt("name");
            if (name.text().trim().isEmpty()) {
                problems.add(String.format(EMPTY_VALUE_WARNING_MESSAGE, "name"));
            }
            NodeList display = info.getAt("display-name");
            if (display.text().trim().isEmpty()) {
                problems.add(String.format(EMPTY_VALUE_WARNING_MESSAGE, "display name"));
            }
            NodeList version = info.getAt("version");
            if (version.text().trim().isEmpty()) {
                problems.add(String.format(EMPTY_VALUE_WARNING_MESSAGE, "version"));
            }

            NodeList vendor = info.getAt("vendor");
            NodeList vendorName = vendor.getAt("name");
            if (vendorName.text().trim().isEmpty()) {
                problems.add(String.format(EMPTY_VALUE_WARNING_MESSAGE, "vendor name"));
            }

            NodeList description = info.getAt("description");
            if (description.text().trim().isEmpty()) {
                problems.add(String.format(EMPTY_VALUE_WARNING_MESSAGE, "description"));
            }

            NodeList vendorUrl = vendor.getAt("url");
            if (vendorUrl.text().trim().isEmpty()) {
                problems.add(String.format(EMPTY_VALUE_WARNING_MESSAGE, "vendor url"));
            }
        }
        if (!problems.isEmpty()) {
            task.getProblems().addAll(problems);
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
