/*
 * Copyright 2016 Rod MacKenzie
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


import com.github.rodm.teamcity.internal.PluginDefinitionValidationAction
import com.github.rodm.teamcity.tasks.ValidatePlugin
import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

import static com.github.rodm.teamcity.internal.PluginDefinitionValidationAction.NO_BEAN_CLASSES_WARNING_MESSAGE
import static com.github.rodm.teamcity.internal.PluginDefinitionValidationAction.NO_BEAN_CLASS_ATTRIBUTE_WARNING_MESSAGE
import static com.github.rodm.teamcity.internal.PluginDefinitionValidationAction.NO_BEAN_CLASS_WARNING_MESSAGE
import static com.github.rodm.teamcity.internal.PluginDefinitionValidationAction.NO_DEFINITION_WARNING_MESSAGE
import static org.hamcrest.CoreMatchers.containsString
import static org.hamcrest.CoreMatchers.not
import static org.hamcrest.MatcherAssert.assertThat
import static org.hamcrest.Matchers.hasItem

@SuppressWarnings(['ConfigurationAvoidance', 'GroovyAccessibility'])
class ValidateDefinitionActionTest {

    public static final String BEAN_DEFINITION_FILE = """<?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE beans PUBLIC "-//SPRING//DTD BEAN//EN" "http://www.springframework.org/dtd/spring-beans.dtd">
            <beans default-autowire="constructor">
                <bean id="examplePlugin" class="example.Plugin"/>
            </beans>
        """

    public static final String MISSING_CLASS_DEFINITION_FILE = """<?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE beans PUBLIC "-//SPRING//DTD BEAN//EN" "http://www.springframework.org/dtd/spring-beans.dtd">
            <beans default-autowire="constructor">
                <bean id="examplePlugin"/>
            </beans>
        """

    public static final String EMPTY_BEAN_DEFINITION_FILE = """<?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE beans PUBLIC "-//SPRING//DTD BEAN//EN" "http://www.springframework.org/dtd/spring-beans.dtd">
            <beans default-autowire="constructor">
            </beans>
        """

    private static final String SERVER_DEFINITION_PATTERN = 'META-INF/build-server-plugin.*.xml'
    private static final String AGENT_DEFINITION_PATTERN = 'META-INF/build-agent-plugin.*.xml'

    private static final String NO_DEFINITION_WARNING = NO_DEFINITION_WARNING_MESSAGE.substring(4)
    private static final String NO_BEAN_CLASS_WARNING = NO_BEAN_CLASS_WARNING_MESSAGE.substring(4)
    private static final String NO_BEAN_CLASSES_WARNING = NO_BEAN_CLASSES_WARNING_MESSAGE.substring(4)
    private static final String NO_BEAN_CLASS_ATTRIBUTE_WARNING = NO_BEAN_CLASS_ATTRIBUTE_WARNING_MESSAGE.substring(4)

    @TempDir
    File projectDir

    private Project project
    private File pluginFile
    private ValidatePlugin validateTask

    private static void createPluginArchive(File archive, String jarPath, File... files) {
        archive.parentFile.mkdirs()
        ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(archive))
        Path base = archive.toPath().parent
        for (File file : files) {
            String path = base.relativize(file.toPath()).toString().replace('\\', '/')
            String name = path.endsWith(".jar") ? jarPath + "/" + path : path
            zos.putNextEntry(new ZipEntry(name))
            file.withInputStream { input ->
                zos << input
            }
            zos.closeEntry()
        }
        zos.close()
    }

    private static void createJarArchive(File archive, File... files) {
        Path base = archive.toPath().parent
        try (JarOutputStream jos = new JarOutputStream(new FileOutputStream(archive))) {
            for (File file : files) {
                String path = base.relativize(file.toPath()).toString().replace('\\', '/')
                jos.putNextEntry(new JarEntry(path))
                file.withInputStream { input ->
                    jos << input
                }
                jos.closeEntry()
            }
        }
    }

    private File createFile(String path, String contents = '') {
        def file = project.file(path)
        file.parentFile.mkdirs()
        file << contents
        return file
    }

    @BeforeEach
    void setup() {
        project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        pluginFile = project.file('plugin.zip')
        validateTask = project.tasks.create('validatePlugin', ValidatePlugin)
        validateTask.getInputFile().set(pluginFile)
    }

    @Nested
    class ServerPluginValidation {

        private static PluginDefinitionValidationAction validationAction() {
            new PluginDefinitionValidationAction('server', SERVER_DEFINITION_PATTERN)
        }

        private void createPluginArchive(File archive, File... files) {
            createPluginArchive(archive, 'server', files)
        }

        @Test
        void 'log warning message for missing plugin definition files'() {
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            assertThat(validateTask.problems, hasItem(containsString(NO_DEFINITION_WARNING)))
        }

        @Test
        void 'no warning message with plugin definition'() {
            def definitionFile = createFile('META-INF/build-server-plugin.xml', BEAN_DEFINITION_FILE)
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile)
            createPluginArchive(pluginFile, 'server', jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            assertThat(validateTask.problems, not(hasItem(containsString(NO_DEFINITION_WARNING))))
        }

        @Test
        void 'log warning message for empty definition file'() {
            File definitionFile = createFile('META-INF/build-server-plugin.xml', EMPTY_BEAN_DEFINITION_FILE)
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            String expectedMessage = String.format(NO_BEAN_CLASSES_WARNING, 'build-server-plugin.xml')
            assertThat(validateTask.problems, hasItem(containsString(expectedMessage)))
        }

        @Test
        void 'log warning message for missing class'() {
            File definitionFile = createFile('META-INF/build-server-plugin.xml', BEAN_DEFINITION_FILE)
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            String expectedMessage = String.format(NO_BEAN_CLASS_WARNING, 'build-server-plugin.xml', 'example.Plugin')
            assertThat(validateTask.problems, hasItem(containsString(expectedMessage)))
        }

        @Test
        void 'no warning message with class'() {
            File definitionFile = createFile('META-INF/build-server-plugin.xml', BEAN_DEFINITION_FILE)
            def classFile = createFile('example/Plugin.class')
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile, classFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            String expectedMessage = String.format(NO_BEAN_CLASS_WARNING, 'build-server-plugin.xml', 'example.Plugin')
            assertThat(validateTask.problems, not(hasItem(containsString(expectedMessage))))
        }

        @Test
        void 'log warning message for missing class attribute'() {
            File definitionFile = createFile('META-INF/build-server-plugin.xml', MISSING_CLASS_DEFINITION_FILE)
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            String expectedMessage = String.format(NO_BEAN_CLASS_ATTRIBUTE_WARNING, 'build-server-plugin.xml')
            assertThat(validateTask.problems, hasItem(containsString(expectedMessage)))
        }
    }

    @Nested
    class AgentPluginValidation {

        private static PluginDefinitionValidationAction validationAction() {
            new PluginDefinitionValidationAction('lib', AGENT_DEFINITION_PATTERN)
        }

        private void createPluginArchive(File archive, File... files) {
            createPluginArchive(archive, 'lib', files)
        }

        @Test
        void 'log warning message for missing plugin definition files'() {
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            assertThat(validateTask.problems, hasItem(containsString(NO_DEFINITION_WARNING)))
        }

        @Test
        void 'no warning message with plugin definition'() {
            def definitionFile = createFile('META-INF/build-agent-plugin.xml', BEAN_DEFINITION_FILE)
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            assertThat(validateTask.problems, not(hasItem(containsString(NO_DEFINITION_WARNING))))
        }

        @Test
        void 'log warning message for empty definition file'() {
            File definitionFile = createFile('META-INF/build-agent-plugin.xml', EMPTY_BEAN_DEFINITION_FILE)
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            String expectedMessage = String.format(NO_BEAN_CLASSES_WARNING, 'build-agent-plugin.xml')
            assertThat(validateTask.problems, hasItem(containsString(expectedMessage)))
        }

        @Test
        void 'log warning message for missing class'() {
            File definitionFile = createFile('META-INF/build-agent-plugin.xml', BEAN_DEFINITION_FILE)
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            String expectedMessage = String.format(NO_BEAN_CLASS_WARNING, 'build-agent-plugin.xml', 'example.Plugin')
            assertThat(validateTask.problems, hasItem(containsString(expectedMessage)))
        }

        @Test
        void 'no warning message with class'() {
            File definitionFile = createFile('META-INF/build-agent-plugin.xml', BEAN_DEFINITION_FILE)
            def classFile = createFile('example/Plugin.class')
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile, classFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            String expectedMessage = String.format(NO_BEAN_CLASS_WARNING, 'build-server-plugin.xml', 'example.Plugin')
            assertThat(validateTask.problems, not(hasItem(containsString(expectedMessage))))
        }

        @Test
        void 'log warning message for missing class attribute'() {
            File definitionFile = createFile('META-INF/build-agent-plugin.xml', MISSING_CLASS_DEFINITION_FILE)
            def jarFile = createFile('plugin.jar')
            createJarArchive(jarFile, definitionFile)
            createPluginArchive(pluginFile, jarFile)
            Action<Task> validationAction = validationAction()

            validationAction.execute(validateTask)

            String expectedMessage = String.format(NO_BEAN_CLASS_ATTRIBUTE_WARNING, 'build-agent-plugin.xml')
            assertThat(validateTask.problems, hasItem(containsString(expectedMessage)))
        }
    }
}
