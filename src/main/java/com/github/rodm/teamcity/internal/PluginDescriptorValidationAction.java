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
import org.xml.sax.SAXException;
import org.xml.sax.SAXNotRecognizedException;
import org.xml.sax.SAXNotSupportedException;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;

public class PluginDescriptorValidationAction implements ValidationAction {

    private final String name;

    private final List<String> problems = new ArrayList<>();

    public PluginDescriptorValidationAction(String name) {
        this.name = name;
    }

    @Override
    public void execute(ValidatePlugin task) {
        try (JarFile jarFile = new JarFile(task.getInputFile().get().getAsFile())) {
            ZipEntry entry = jarFile.getEntry("teamcity-plugin.xml");
            if (entry == null) {
                problems.add("Missing plugin descriptor");
            } else {
                try (Reader reader = new InputStreamReader(jarFile.getInputStream(entry))) {
                    SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
                    setProperty(factory, XMLConstants.ACCESS_EXTERNAL_SCHEMA);
                    setProperty(factory, XMLConstants.ACCESS_EXTERNAL_DTD);
                    URL url = this.getClass().getResource("/schema/" + name);
                    Schema schema = factory.newSchema(url);
                    Validator validator = schema.newValidator();
                    PluginDescriptorErrorHandler errorHandler = new PluginDescriptorErrorHandler(problems);
                    validator.setErrorHandler(errorHandler);
                    validator.validate(new StreamSource(reader));
                }
            }
        }
        catch (IOException | SAXException e) {
            problems.add("Error validating plugin descriptor: " + e.getMessage());
        }
        if (!problems.isEmpty()) {
            task.getProblems().addAll(problems);
        }
    }

    private static void setProperty(SchemaFactory factory, String uri) {
        try {
            factory.setProperty(uri, "");
        }
        catch (SAXNotRecognizedException | SAXNotSupportedException e) {
            // ignore
        }
    }
}
