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
package org.gradle.kotlin.dsl

import com.github.rodm.teamcity.TeamCityEnvironment
import com.github.rodm.teamcity.TeamCityEnvironments

/**
 * Creates and configures an environment.
 */
inline fun <reified T : TeamCityEnvironment> TeamCityEnvironments.create(name: String, noinline configuration: T.() -> Unit): T =
    create(name, T::class.java, configuration)

/**
 * Defines and configures an environment.
 */
inline fun <reified T : TeamCityEnvironment> TeamCityEnvironments.register(name: String, noinline configuration :T.() -> Unit) {
    register(name, T::class.java, configuration)
}
