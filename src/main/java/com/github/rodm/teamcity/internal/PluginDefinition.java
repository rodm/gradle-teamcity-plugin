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

import java.io.IOException;
import java.util.List;

public class PluginDefinition {

    private final String source;
    private final String name;
    private final List<PluginBean> beans;

    public PluginDefinition(String source, String name, List<PluginBean> beans) {
        this.source = source;
        this.name = name;
        this.beans = beans;
    }

    public String getSource() {
        return source;
    }

    public String getName() {
        return name;
    }

    public List<PluginBean> getBeans() throws IOException {
            return beans;
    }
}
