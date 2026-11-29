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
package io.github.rejeb.dataform.language.util;

import com.intellij.execution.configurations.GeneralCommandLine;
import com.intellij.execution.process.CapturingProcessHandler;
import com.intellij.execution.process.ProcessOutput;
import com.intellij.execution.util.ExecUtil;
import com.intellij.javascript.nodejs.interpreter.NodeJsInterpreterManager;
import com.intellij.javascript.nodejs.interpreter.local.NodeJsLocalInterpreter;
import com.intellij.javascript.nodejs.npm.NpmManager;
import com.intellij.javascript.nodejs.settings.NodeSettingsConfigurable;
import com.intellij.javascript.nodejs.util.NodePackage;
import com.intellij.notification.*;
import com.intellij.openapi.application.Application;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.progress.ProcessCanceledException;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.SystemInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.StringJoiner;

public class NodeJsNpmUtils {

    private static final int GLOBAL_INSTALL_TIMEOUT_MS = 10 * 60 * 1000;

    private static final @NotNull Logger LOGGER = Logger.getInstance(NodeJsNpmUtils.class);
    private static final int NPM_PREFIX_TIMEOUT_MS = 5_000;

    /**
     * Resolves the directory npm installs global packages into, querying {@code npm config get prefix}
     * only when called outside the EDT and outside a read action. In those contexts the interpreter-based
     * fallback is used instead, because spawning npm can block for several seconds (especially on
     * Windows) and blocking a read action stalls every write action behind it.
     *
     * @param npmExecutable     the npm executable configured for the project
     * @param interpreterBinDir the directory of the project's {@code node} executable, whose installation is
     *                          used when npm cannot be queried
     */
    public static Optional<Path> findNodeInstallDir(@NotNull Path npmExecutable, @Nullable Path interpreterBinDir) {
        Optional<Path> systemPath = queryNpmPrefix(npmExecutable);
        return systemPath.isPresent()
                ? systemPath
                : Optional.ofNullable(interpreterBinDir).map(NodeJsNpmUtils::installDirOf);
    }

    /**
     * Resolves the directory of the {@code node} executable of the interpreter configured for the project.
     * The npm prefix can point elsewhere: a {@code prefix} set in {@code .npmrc}, or {@code %APPDATA%\npm}
     * on Windows, holds the global packages but not {@code node}.
     *
     * @return empty when the project has no local Node interpreter
     */
    public static Optional<Path> interpreterBinDir(@NotNull Project project) {
        return Optional.ofNullable(NodeJsInterpreterManager.getInstance(project).getInterpreter())
                .map(NodeJsLocalInterpreter::tryCast)
                .map(NodeJsLocalInterpreter::getInterpreterSystemDependentPath)
                .filter(path -> !path.isEmpty())
                .map(Path::of)
                .map(Path::getParent);
    }

    private static Path installDirOf(@NotNull Path binDir) {
        Path parent = binDir.getParent();
        return SystemInfo.isWindows || parent == null ? binDir : parent;
    }

    private static Optional<Path> queryNpmPrefix(Path npmExecutable) {
        Application application = ApplicationManager.getApplication();
        if (application.isDispatchThread()) {
            LOGGER.warn("Skipping 'npm config get prefix' on EDT, falling back to the configured interpreter");
            return Optional.empty();
        }
        if (application.isReadAccessAllowed()) {
            LOGGER.warn("Skipping 'npm config get prefix' under a read action, "
                    + "falling back to the configured interpreter");
            return Optional.empty();
        }
        GeneralCommandLine cmd = new GeneralCommandLine(npmExecutable.toFile().getAbsolutePath(), "config", "get", "prefix");
        try {
            ProcessOutput output = ExecUtil.execAndGetOutput(cmd, NPM_PREFIX_TIMEOUT_MS);
            if (output.isTimeout() || output.getExitCode() != 0) {
                LOGGER.warn("'npm config get prefix' failed (timeout=" + output.isTimeout()
                        + ", exitCode=" + output.getExitCode() + ")");
                return Optional.empty();
            }
            return output.getStdoutLines().stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .findFirst()
                    .map(Path::of);
        } catch (Exception e) {
            LOGGER.warn("Unable to resolve the npm prefix", e);
            return Optional.empty();
        }
    }

    public static Optional<Path> findValidNpmPath(Project project) {
        try {
            NpmManager npmManager = NpmManager.getInstance(project);
            Optional<NodePackage> npmPackage = Optional.ofNullable(npmManager.getPackage());
            return npmPackage.map(NodePackage::getSystemDependentPath).filter(path -> !path.isEmpty()).map(Path::of);
        } catch (ProcessCanceledException e) {
            throw e;
        } catch (Exception e) {
            LOGGER.error("Error retrieving npm path", e);
            return Optional.empty();
        }
    }

    public static InstallResult installNodeJsLib(String libName,
                                                 File npmFile, File nodeBinDir,
                                                 File nodeInstallDir) {
        LOGGER.info("Installing " + libName + "...");
        GeneralCommandLine cmd = new GeneralCommandLine(npmFile.getAbsolutePath(), "install", libName, "-g",
                "--prefix", nodeInstallDir.getAbsolutePath())
                .withEnvironment("PATH", pathWith(nodeBinDir.toPath()))
                .withRedirectErrorStream(true)
                .withCharset(StandardCharsets.UTF_8);
        try {
            ProcessOutput output = new CapturingProcessHandler(cmd).runProcess(GLOBAL_INSTALL_TIMEOUT_MS);
            if (output.isTimeout()) {
                return InstallResult.error("npm did not finish installing " + libName + " within 10 minutes");
            }
            if (output.getExitCode() != 0) {
                return InstallResult.error("npm exited with code " + output.getExitCode() + ":\n" + output.getStdout());
            }
            LOGGER.info(libName + " installed successfully.");
            return InstallResult.ok();
        } catch (Exception e) {
            LOGGER.error("Error installing " + libName, e);
            return InstallResult.error(e.getMessage());
        }
    }

    /**
     * @param binDir the directory of a Node interpreter
     * @return the {@code node} executable of that directory
     */
    public static Path nodeExecutable(@NotNull Path binDir) {
        return binDir.resolve(SystemInfo.isWindows ? "node.exe" : "node");
    }

    /**
     * @param binDirs the directories to search first, in this order; null entries and repeats are skipped
     * @return the {@code PATH} of the IDE with those directories searched first
     */
    public static String pathWith(Path... binDirs) {
        StringJoiner path = new StringJoiner(File.pathSeparator);
        Arrays.stream(binDirs)
                .filter(Objects::nonNull)
                .map(dir -> dir.toAbsolutePath().toString())
                .distinct()
                .forEach(path::add);
        String systemPath = System.getenv("PATH");
        if (systemPath != null && !systemPath.isEmpty()) {
            path.add(systemPath);
        }
        return path.toString();
    }

    public static Optional<Path> getGlobalNodeModulesPath(Path nodeInstallDir) {
        String nodeModulesDir = SystemInfo.isWindows ? "node_modules" : "lib/node_modules";
        return Optional.of(nodeInstallDir.resolve(nodeModulesDir)).filter(path -> path.toFile().exists());
    }

    public static void showNpmConfigurationDialog(Project project) {
        DataformNotifications.create("Npm not available",
                        "Npm is not configured.\n\nwould you like to open the settings?",
                        NotificationType.INFORMATION)
                .addAction(NotificationAction.createSimpleExpiring("Configure nodeJs", () -> openNodeJsSettings(project)))
                .notify(project);
    }

    private static void openNodeJsSettings(Project project) {
        NodeSettingsConfigurable.showSettingsDialog(project);
    }
}

