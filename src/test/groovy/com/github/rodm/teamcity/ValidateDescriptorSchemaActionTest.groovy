/*
 * Copyright 2018 Rod MacKenzie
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

package com.github.rodm.teamcity

import com.github.rodm.teamcity.internal.PluginDescriptorValidationAction
import com.github.rodm.teamcity.tasks.ValidatePlugin
import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

import static org.hamcrest.CoreMatchers.containsString
import static org.hamcrest.CoreMatchers.hasItem
import static org.hamcrest.CoreMatchers.not
import static org.hamcrest.MatcherAssert.assertThat

@SuppressWarnings('ConfigurationAvoidance')
class ValidateDescriptorSchemaActionTest {

    private Project project
    private ValidatePlugin validateTask
    private File descriptorFile

    @BeforeEach
    void setup(@TempDir File projectDir) {
        project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        validateTask = project.tasks.create('validatePlugin', ValidatePlugin)

        descriptorFile = project.file('teamcity-plugin.xml')
        descriptorFile << '''<?xml version="1.0" encoding="UTF-8"?>
        <teamcity-plugin>
            <info>
                <name>name</name>
                <display-name>display name</display-name>
                <version>version</version>
                <description>plugin description</description>
                <vendor>
                    <name>vendor name</name>
                    <url>http://example.com</url>
                </vendor>
            </info>
            <deployment allow-runtime-reload='true' node-responsibilities-aware='true'/>
        </teamcity-plugin>
        '''
        def pluginFile = project.file('plugin.jar')
        createJar(pluginFile.toPath(), descriptorFile)
        validateTask.getInputFile().set(pluginFile)
    }

    private static void createJar(Path jarPath, File descriptorFile) {
        jarPath.toFile().parentFile.mkdirs()
        JarOutputStream jos = new JarOutputStream(new FileOutputStream(jarPath.toFile()))
        JarEntry entry = new JarEntry(descriptorFile.name)
        jos.putNextEntry(entry)
        descriptorFile.withInputStream { input ->
            jos << input
        }
        jos.closeEntry()
        jos.close()
    }

    private static validationAction(String schema) {
        new PluginDescriptorValidationAction(schema)
    }

    private static String warningFor(String attribute, String element) {
        return String.format("Attribute '%s' is not allowed to appear in element '%s'", attribute, element)
    }

    @Test
    void 'warn about allow-reload-plugin attribute when using schema for TeamCity 2018_1 and earlier'() {
        def schema = 'teamcity-server-plugin-descriptor.xsd'
        Action<Task> validationAction = validationAction(schema)

        validationAction.execute(validateTask)

        assertThat(validateTask.problems, hasItem(containsString(warningFor('allow-runtime-reload', 'deployment'))))
    }

    @Test
    void 'no warnings when using schema for TeamCity 2018_2 and later'() {
        def schema = '2018.2/teamcity-server-plugin-descriptor.xsd'
        Action<Task> validationAction = validationAction(schema)

        validationAction.execute(validateTask)

        assertThat(validateTask.problems, not(hasItem(containsString(warningFor('allow-runtime-reload', 'deployment')))))
    }

    @Test
    void 'warn about node-responsibilities-aware attribute when using schema for TeamCity 2019_2 and earlier'() {
        def schema = 'teamcity-server-plugin-descriptor.xsd'
        Action<Task> validationAction = validationAction(schema)

        validationAction.execute(validateTask)

        assertThat(validateTask.problems, hasItem(containsString(warningFor('node-responsibilities-aware', 'deployment'))))
    }

    @Test
    void 'no warning about node-responsibilities-aware when using schema for TeamCity 2020_1 and later'() {
        def schema = '2020.1/teamcity-server-plugin-descriptor.xsd'
        Action<Task> validationAction = validationAction(schema)

        validationAction.execute(validateTask)

        assertThat(validateTask.problems, not(hasItem(containsString(warningFor('node-responsibilities-aware', 'deployment')))))
    }
}
