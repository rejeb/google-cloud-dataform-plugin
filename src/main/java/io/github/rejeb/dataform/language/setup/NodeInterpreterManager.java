/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.rejeb.dataform.language.setup;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.SystemInfo;
import io.github.rejeb.dataform.language.util.NodeJsNpmUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

public class NodeInterpreterManager {
    private static NodeInterpreterManager INSTANCE = null;
    private final Project project;
    private final Path nodeInstallDir;
    private final Path npmExecutable;
    private final Path nodeModulesDir;
    private final Path nodeBinDir;
    private final Path globalBinDir;

    private NodeInterpreterManager(@NotNull Project project) {
        this.project = project;
        NodeInstallInfo nodeInstallInfo = loadNodeInstallInfo();
        this.nodeInstallDir = nodeInstallInfo.nodeInstallDir;
        this.npmExecutable = nodeInstallInfo.npmExecutable;
        this.nodeModulesDir = nodeInstallInfo.nodeModulesDir;
        this.nodeBinDir = nodeInstallInfo.nodeBinDir;
        this.globalBinDir = nodeInstallInfo.globalBinDir;
    }

    /**
     * Returns the cached Node.js installation info, re-running the detection only when the project
     * changed or when the configured npm executable is no longer the one previously detected.
     */
    public synchronized static NodeInterpreterManager getInstance(@NotNull Project project) {
        NodeInterpreterManager cached = INSTANCE;
        if (cached == null || cached.project != project || cached.isOutdated(project)) {
            INSTANCE = new NodeInterpreterManager(project);
        }
        return INSTANCE;
    }

    /**
     * Discards the cached detection so that the next {@link #getInstance(Project)} call re-runs it.
     */
    public synchronized static void invalidate() {
        INSTANCE = null;
    }

    private boolean isOutdated(@NotNull Project project) {
        Path currentNpm = NodeJsNpmUtils.findValidNpmPath(project).orElse(null);
        return !Objects.equals(currentNpm, npmExecutable);
    }

    @Nullable
    public Path nodeInstallDir() {
        return nodeInstallDir;
    }

    @Nullable
    public Path npmExecutable() {
        return npmExecutable;
    }

    @Nullable
    public Path nodeModulesDir() {
        return nodeModulesDir;
    }

    /**
     * @return the directory of the {@code node} executable, taken from the project's Node interpreter
     */
    @Nullable
    public Path nodeBinDir() {
        return nodeBinDir;
    }

    /**
     * @return the directory npm writes the commands of global packages to, such as {@code dataform}
     */
    @Nullable
    public Path globalBinDir() {
        return globalBinDir;
    }

    private NodeInstallInfo loadNodeInstallInfo() {
        Optional<Path> npmExecutable = NodeJsNpmUtils.findValidNpmPath(project);
        if (npmExecutable.isEmpty()) {
            return new NodeInstallInfo();
        }
        Path interpreterBinDir = NodeJsNpmUtils.interpreterBinDir(project).orElse(null);
        Optional<Path> prefixDir = NodeJsNpmUtils.findNodeInstallDir(npmExecutable.get(), interpreterBinDir);
        Path globalBinDir = prefixDir.map(dir -> SystemInfo.isWindows ? dir : dir.resolve("bin")).orElse(null);
        Optional<Path> nodeModulesDir = prefixDir.flatMap(NodeJsNpmUtils::getGlobalNodeModulesPath);

        return new NodeInstallInfo(
                prefixDir.orElse(null),
                npmExecutable.get(),
                nodeModulesDir.orElse(null),
                chooseNodeBinDir(interpreterBinDir, globalBinDir),
                globalBinDir
        );
    }

    static @Nullable Path chooseNodeBinDir(@Nullable Path interpreterBinDir, @Nullable Path globalBinDir) {
        return Stream.of(interpreterBinDir, globalBinDir)
                .filter(Objects::nonNull)
                .filter(dir -> Files.isRegularFile(NodeJsNpmUtils.nodeExecutable(dir)))
                .findFirst()
                .orElse(globalBinDir != null ? globalBinDir : interpreterBinDir);
    }

    record NodeInstallInfo(
            @Nullable Path nodeInstallDir,
            @Nullable Path npmExecutable,
            @Nullable Path nodeModulesDir,
            @Nullable Path nodeBinDir,
            @Nullable Path globalBinDir
    ) {
        public NodeInstallInfo() {
            this(null, null, null, null, null);
        }
    }
}
