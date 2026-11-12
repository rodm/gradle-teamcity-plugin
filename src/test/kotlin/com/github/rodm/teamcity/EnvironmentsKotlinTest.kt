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

package com.github.rodm.teamcity

import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.plugins.ExtensionAware
import org.gradle.initialization.GradlePropertiesController
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.register
import org.gradle.testfixtures.ProjectBuilder
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.instanceOf
import org.hamcrest.MatcherAssert.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class EnvironmentsKotlinTest {

    @TempDir
    lateinit var projectDir: File

    private lateinit var project: Project
    private lateinit var teamcity: TeamCityPluginExtension

    @BeforeEach
    fun setup() {
        project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        // workaround for https://github.com/gradle/gradle/issues/13122
        (project as ProjectInternal).services.get(GradlePropertiesController::class.java).loadGradlePropertiesFrom(projectDir)

        project.plugins.apply("io.github.rodm.teamcity-environments")
        teamcity = project.extensions.getByType(TeamCityPluginExtension::class.java)
    }

    operator fun TeamCityPluginExtension.invoke(block: TeamCityPluginExtension.() -> Unit) = block()

    operator fun TeamCityEnvironments.invoke(block: TeamCityEnvironments.() -> Unit) = block()

    private val TeamCityPluginExtension.environments: TeamCityEnvironments get() {
        return (this as ExtensionAware).extensions.getByType(TeamCityEnvironments::class.java)
    }

    @Test
    fun `replace default agent options`() {
        teamcity {
            environments {
                operator fun String.invoke(block: TeamCityEnvironment.() -> Unit) = create(this, block)

                "test" {
                    agentOptions = "-DnewOption1=value1"
                    agentOptions = "-DnewOption2=value2"
                }
            }
        }

        val environment = teamcity.environments.getByName("test")
        assertThat(environment.agentOptions, equalTo("-DnewOption2=value2"))
    }

    @Test
    fun `replace default agent options with multiple values`() {
        teamcity {
            environments {
                operator fun String.invoke(block: TeamCityEnvironment.() -> Unit) = create(this, block)

                "test" {
                    agentOptions = listOf("-Doption1=value1", "-Doption2=value2")
                }
            }
        }

        val environment = teamcity.environments.getByName("test")
        assertThat(environment.agentOptions, equalTo("-Doption1=value1 -Doption2=value2"))
    }

    @Test
    fun `clear default server options`() {
        teamcity {
            environments {
                operator fun String.invoke(block: TeamCityEnvironment.() -> Unit) = create(this, block)

                "test" {
                    serverOptions = emptyList<String>()
                }
            }
        }

        val environment = teamcity.environments.getByName("test")
        assertThat(environment.serverOptions, equalTo(""))
    }

    @Test
    fun `replace default server options`() {
        teamcity {
            environments {
                operator fun String.invoke(block: TeamCityEnvironment.() -> Unit) = create(this, block)

                "test" {
                    serverOptions = "-DnewOption=test"
                }
            }
        }

        val environment = teamcity.environments.getByName("test")
        assertThat(environment.serverOptions, equalTo("-DnewOption=test"))
    }

    @Test
    fun `replace default server options with multiple values`() {
        teamcity {
            environments {
                operator fun String.invoke(block: TeamCityEnvironment.() -> Unit) = create(this, block)

                "test" {
                    serverOptions = listOf("-Doption1=value1", "-Doption2=value2")
                }
            }
        }

        val environment = teamcity.environments.getByName("test")
        assertThat(environment.serverOptions, equalTo("-Doption1=value1 -Doption2=value2"))
    }

    @Test
    fun `improve kotlin dsl by supporting create method`() {
        teamcity {
            environments {
                create("test") {
                    it.version = "2020.1"
                }
            }
        }

        val environment = teamcity.environments.named("test")
        assertThat(environment.get().version as String, equalTo("2020.1"))
    }

    @Test
    fun `improve kotlin dsl by supporting register method`() {
        teamcity {
            environments {
                register("test") {
                    it.version = "2020.1"
                }
            }
        }

        val environment = teamcity.environments.named("test").get()
        assertThat(environment.version as String, equalTo("2020.1"))
    }

    @Test
    fun `extend kotlin dsl by supporting create with type`() {
        teamcity {
            environments {
                create<DockerTeamCityEnvironment>("test") {
                    version = "2026.2"
                }
            }
        }

        val environment = teamcity.environments.named("test").get()
        assertThat(environment, instanceOf(DockerTeamCityEnvironment::class.java))
    }

    @Test
    fun `extend kotlin dsl by supporting register with type`() {
        teamcity {
            environments {
                register<DockerTeamCityEnvironment>("test") {
                    version = "2026.2"
                }
            }
        }

        val environment = teamcity.environments.named("test").get()
        assertThat(environment, instanceOf(DockerTeamCityEnvironment::class.java))
    }

    @Test
    fun `set java home`() {
        teamcity {
            environments {
                register("test") {
                    it.version = "2020.1"
                    it.javaHome = "/opt/java1.8.0"
                }
            }
        }

        val environment = teamcity.environments.named("test").get() as LocalTeamCityEnvironment
        assertThat(environment.javaHome, equalTo("/opt/java1.8.0"))
    }
}
