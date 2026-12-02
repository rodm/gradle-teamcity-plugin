/*
 * Copyright 2026 Rod MacKenzie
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
package com.github.rodm.teamcity.tasks;

import com.github.rodm.teamcity.ValidationMode;
import com.github.rodm.teamcity.internal.ValidationAction;
import org.gradle.api.Action;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.TRUNCATE_EXISTING;

@CacheableTask
public abstract class ValidatePlugin extends DefaultTask {

    private static final String PLUGIN_VALIDATION_MESSAGE = "Plugin validation finished with warnings";

    private final List<String> problems = new ArrayList<>();

    public ValidatePlugin() {
        setDescription("Validate TeamCity plugin");
        onlyIf(task -> getInputFile().get().getAsFile().exists());
        getAllowSnapshots().convention(false);
    }

    @Input abstract Property<Boolean> getAllowSnapshots();

    /**
     * Specifies whether the build should break when plugin verifications fails.
     */
    @Input
    public abstract Property<ValidationMode> getValidationMode();

    @InputFile
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract RegularFileProperty getInputFile();

    /**
     * Returns the output file to store the report in.
     */
    @OutputFile
    public abstract RegularFileProperty getOutputFile();

    @Internal
    public List<String> getProblems() {
        return problems;
    }

    public void doFirst(ValidationAction action) {
        super.doFirst((Action) action);
    }

    @TaskAction
    protected void validatePlugin() {
        try {
            File outputFile = getOutputFile().get().getAsFile();
            Files.write(outputFile.toPath(), problems, CREATE, TRUNCATE_EXISTING);

            if (problems.isEmpty()) {
                getLogger().info("Plugin validation finished without warnings.");
            } else {
                switch (getValidationMode().get()) {
                    case IGNORE:
                        getLogger().info(PLUGIN_VALIDATION_MESSAGE);
                        break;
                    case WARN:
                        getLogger().warn(PLUGIN_VALIDATION_MESSAGE);
                        break;
                    case FAIL:
                        getLogger().warn(PLUGIN_VALIDATION_MESSAGE);
                        throw new GradleException("Plugin validation failed");
                }
            }
        }
        catch (IOException e) {
            throw new GradleException("Failure reading plugin archive", e);
        }
    }
}
