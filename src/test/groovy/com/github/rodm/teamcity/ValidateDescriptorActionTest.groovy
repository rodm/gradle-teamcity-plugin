/*
 * Copyright 2017 Rod MacKenzie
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

import com.github.rodm.teamcity.internal.PluginDescriptorContentsValidationAction
import com.github.rodm.teamcity.tasks.ValidatePlugin
import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

import static org.hamcrest.CoreMatchers.containsString
import static org.hamcrest.CoreMatchers.hasItem
import static org.hamcrest.CoreMatchers.not
import static org.hamcrest.MatcherAssert.assertThat

@SuppressWarnings(['ConfigurationAvoidance', 'GroovyAccessibility'])
class ValidateDescriptorActionTest {

    private static final String EMPTY_VALUE_WARNING = PluginDescriptorContentsValidationAction.EMPTY_VALUE_WARNING_MESSAGE

    @TempDir
    File projectDir

    private Project project
    private File pluginFile
    private File descriptorFile
    private ValidatePlugin validateTask

    private static void createPluginArchive(File file, File descriptor, String... paths) {
        file.parentFile.mkdirs()
        ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(file))
        zos.putNextEntry(new ZipEntry(descriptor.name))
        descriptor.withInputStream {input ->
            zos << input
        }
        zos.closeEntry()
        for (String path : paths) {
            zos.putNextEntry(new ZipEntry(path))
            zos.closeEntry()
        }
        zos.close()
    }

    @BeforeEach
    void setup() {
        project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        pluginFile = project.file('plugin.zip')
        descriptorFile = project.file('teamcity-plugin.xml')
        validateTask = project.tasks.create('validatePlugin', ValidatePlugin)
        validateTask.getInputFile().set(pluginFile)
    }

    static private PluginDescriptorContentsValidationAction validationAction() {
        new PluginDescriptorContentsValidationAction()
    }

    @Test
    void 'warn about required descriptor values being empty'() {
        descriptorFile << '''<?xml version="1.0" encoding="UTF-8"?>
        <teamcity-plugin>
            <info>
                <name> </name>
                <display-name> </display-name>
                <version> </version>
                <vendor>
                    <name> </name>
                </vendor>
            </info>
        </teamcity-plugin>
        '''
        createPluginArchive(pluginFile, descriptorFile)

        Action<Task> validationAction = validationAction()
        validationAction.execute(validateTask)

        assertThat(validateTask.problems, hasItem(containsString(warningFor('name'))))
        assertThat(validateTask.problems, hasItem(containsString(warningFor('display name'))))
        assertThat(validateTask.problems, hasItem(containsString(warningFor('version'))))
        assertThat(validateTask.problems, hasItem(containsString(warningFor('vendor name'))))
    }

    @Test
    void 'warn about empty descriptor values required for publishing a plugin'() {
        // publishing a plugin to the JetBrains TeamCity Plugin Repository, https://plugins.jetbrains.com/teamcity
        // requires the description and vendor url descriptor elements to be populated
        descriptorFile << '''<?xml version="1.0" encoding="UTF-8"?>
        <teamcity-plugin>
            <info>
                <name>plugin </name>
                <display-name>Example plugin</display-name>
                <version>1.0</version>
                <vendor>
                    <name>example</name>
                </vendor>
            </info>
        </teamcity-plugin>
        '''
        createPluginArchive(pluginFile, descriptorFile)

        Action<Task> validationAction = validationAction()
        validationAction.execute(validateTask)

        assertThat(validateTask.problems, hasItem(containsString(warningFor('description'))))
        assertThat(validateTask.problems, hasItem(containsString(warningFor('vendor url'))))
    }

    @Test
    void 'no warnings when required descriptor values are not empty'() {
        descriptorFile << '''<?xml version="1.0" encoding="UTF-8"?>
        <teamcity-plugin>
            <info>
                <name>name</name>
                <display-name>display name</display-name>
                <description>plugin description</description>
                <version>version</version>
                <vendor>
                    <name>vendor name</name>
                    <url>http://example.com</url>
                </vendor>
            </info>
        </teamcity-plugin>
        '''
        createPluginArchive(pluginFile, descriptorFile)

        Action<Task> validationAction = validationAction()
        validationAction.execute(validateTask)

        assertThat(validateTask.problems, not(hasItem(containsString(warningFor('name')))))
        assertThat(validateTask.problems, not(hasItem(containsString(warningFor('display name')))))
        assertThat(validateTask.problems, not(hasItem(containsString(warningFor('version')))))
        assertThat(validateTask.problems, not(hasItem(containsString(warningFor('vendor name')))))
        assertThat(validateTask.problems, not(hasItem(containsString(warningFor('description')))))
        assertThat(validateTask.problems, not(hasItem(containsString(warningFor('vendor url')))))
    }

    private static String warningFor(String name) {
        return String.format(EMPTY_VALUE_WARNING, name)
    }
}
