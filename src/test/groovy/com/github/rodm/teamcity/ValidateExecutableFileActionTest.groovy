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

import com.github.rodm.teamcity.internal.PluginExecutableFilesValidationAction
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

import static org.hamcrest.MatcherAssert.assertThat
import static org.hamcrest.Matchers.containsString
import static org.hamcrest.Matchers.hasItem
import static org.hamcrest.Matchers.not

@SuppressWarnings(['ConfigurationAvoidance', 'GroovyAccessibility'])
class ValidateExecutableFileActionTest {

    private static final String AGENT_PLUGIN_DESCRIPTOR = '''<?xml version="1.0" encoding="UTF-8"?>
        <teamcity-agent-plugin>
          <tool-deployment>
            <layout>
              <executable-files>
                <include name="test1"/>
                <include name="bin/test2"/>
              </executable-files>
            </layout>
          </tool-deployment>
        </teamcity-agent-plugin>
    '''

    private static final String MISSING_EXECUTABLE_FILE_WARNING = PluginExecutableFilesValidationAction.MISSING_EXECUTABLE_FILE_WARNING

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

    private static validationAction() {
        new PluginExecutableFilesValidationAction()
    }

    @BeforeEach
    void setup() {
        project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        pluginFile = project.file("plugin.zip")
        descriptorFile = project.file('teamcity-plugin.xml')
        descriptorFile << AGENT_PLUGIN_DESCRIPTOR
        validateTask = project.tasks.create('validatePlugin', ValidatePlugin)
        validateTask.getInputFile().set(pluginFile)
    }

    @Test
    void 'output warning when executable file is missing'() {
        createPluginArchive(pluginFile, descriptorFile, 'test1')
        Action<Task> validationAction = validationAction()

        validationAction.execute(validateTask)

        String warning = String.format(MISSING_EXECUTABLE_FILE_WARNING, 'bin/test2')
        assertThat(validateTask.problems, hasItem(containsString(warning)))
    }

    @Test
    void 'does not output warning when executable file is present'() {
        createPluginArchive(pluginFile, descriptorFile, 'test1', 'bin/test2')
        Action<Task> validationAction =  validationAction()

        validationAction.execute(validateTask)

        String warning = String.format(MISSING_EXECUTABLE_FILE_WARNING, 'bin/test2')
        assertThat(validateTask.problems, not(hasItem(containsString(warning))))
    }
}
