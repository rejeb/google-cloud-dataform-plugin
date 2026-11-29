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

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.intellij.execution.configurations.GeneralCommandLine;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.SystemInfo;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VfsUtil;
import com.intellij.openapi.vfs.VirtualFile;
import io.github.rejeb.dataform.language.settings.DataformToolsSettings;
import io.github.rejeb.dataform.language.util.DataformPaths;
import io.github.rejeb.dataform.language.util.NodeJsNpmUtils;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static io.github.rejeb.dataform.language.setup.DataformInstaller.findDataformLibRootDir;

public final class DataformInterpreterManagerImpl implements DataformInterpreterManager {
    private static final Logger LOGGER = Logger.getInstance(DataformInterpreterManagerImpl.class);
    private static final String COMPILE_TIMEOUT = "5m";
    private final Project project;

    public DataformInterpreterManagerImpl(@NotNull Project project) {
        this.project = project;
    }

    @Override
    public Optional<VirtualFile> dataformCorePath() {
        String configured = DataformToolsSettings.getInstance().getCoreInstallPath();
        if (!configured.isBlank()) {
            return Optional.ofNullable(
                    LocalFileSystem.getInstance().findFileByIoFile(new File(configured))
            );
        }

        return findDataformLibRootDir(NodeInterpreterManager.getInstance(project))
                .map(dir -> dir.resolve("core"))
                .map(dir -> LocalFileSystem.getInstance().findFileByIoFile(dir.toFile()));
    }

    @Override
    public String currentDataformCoreVersion() {
        return dataformCorePath().map(coreDir -> {
            VirtualFile packageJson = coreDir.findChild("package.json");
            if (packageJson == null) return null;
            try {
                String content = VfsUtil.loadText(packageJson);
                JsonObject json = JsonParser.parseString(content).getAsJsonObject();
                return json.get("version").getAsString();
            } catch (Exception e) {
                return null;
            }
        }).orElse(null);
    }

    @Override
    public Optional<GeneralCommandLine> buildDataformCompileCommand() {
        return buildDataformCommand(List.of("compile", "--json", "--timeout=" + COMPILE_TIMEOUT));
    }

    @Override
    public Optional<GeneralCommandLine> buildDataformCommand(@NotNull List<String> arguments) {
        NodeInterpreterManager nodeInterpreterManager = NodeInterpreterManager.getInstance(project);
        Path nodeBinDir = nodeInterpreterManager.nodeBinDir();
        if (nodeBinDir == null) return Optional.empty();

        String pathEnv = NodeJsNpmUtils.pathWith(nodeBinDir, nodeInterpreterManager.globalBinDir());

        Optional<GeneralCommandLine> nodeCommand =
                buildNodeCommand(nodeBinDir, nodeInterpreterManager.nodeModulesDir(), pathEnv, arguments);
        if (nodeCommand.isPresent()) {
            LOGGER.info("Run dataform using node : " + nodeCommand.get().getCommandLineString());
            return nodeCommand;
        }

        if (SystemInfo.isWindows) {
            Optional<String> gitBashPath = findGitBash();
            if (gitBashPath.isPresent()) {
                GeneralCommandLine value = buildGitBashCommand(Path.of(gitBashPath.get()), pathEnv, arguments);
                LOGGER.info("Run dataform using gitbash : " + value.getCommandLineString());
                return Optional.of(value);
            } else {
                GeneralCommandLine cmd = buildDefaultCommand("dataform.cmd", arguments);
                cmd.getEnvironment().put("PATH", pathEnv);
                LOGGER.info("Run dataform using cmd : " + cmd.getCommandLineString());
                return Optional.of(cmd);
            }
        } else {
            GeneralCommandLine cmd = buildDefaultCommand("dataform", arguments);
            cmd.getEnvironment().put("PATH", pathEnv);
            return Optional.of(cmd);
        }
    }

    private Optional<GeneralCommandLine> buildNodeCommand(@NotNull Path nodeBinDir,
                                                          Path nodeModulesDir,
                                                          @NotNull String pathEnv,
                                                          @NotNull List<String> arguments) {
        if (nodeModulesDir == null) return Optional.empty();

        Path nodeExecutable = NodeJsNpmUtils.nodeExecutable(nodeBinDir);
        if (!nodeExecutable.toFile().isFile()) return Optional.empty();

        Optional<Path> cliEntry = resolveCliEntryPoint(nodeModulesDir.resolve("@dataform").resolve("cli"));
        return cliEntry.map(entry -> {
            GeneralCommandLine cmd = new GeneralCommandLine()
                    .withExePath(nodeExecutable.toAbsolutePath().toString())
                    .withParameters(entry.toAbsolutePath().toString())
                    .withParameters(arguments)
                    .withWorkDirectory(project.getBasePath());
            cmd.getEnvironment().put("PATH", pathEnv);
            return cmd;
        });
    }

    private Optional<Path> resolveCliEntryPoint(@NotNull Path cliPackageDir) {
        File packageJson = cliPackageDir.resolve("package.json").toFile();
        if (!packageJson.isFile()) return Optional.empty();
        try {
            JsonObject json = JsonParser.parseString(
                    java.nio.file.Files.readString(packageJson.toPath())).getAsJsonObject();
            String bin = readCliBin(json);
            if (bin == null) return Optional.empty();
            Path entry = cliPackageDir.resolve(bin).normalize();
            return entry.toFile().isFile() ? Optional.of(entry) : Optional.empty();
        } catch (Exception e) {
            LOGGER.warn("Unable to read the @dataform/cli entry point", e);
            return Optional.empty();
        }
    }

    private static String readCliBin(@NotNull JsonObject packageJson) {
        if (!packageJson.has("bin")) return null;
        if (packageJson.get("bin").isJsonPrimitive()) {
            return packageJson.get("bin").getAsString();
        }
        JsonObject bin = packageJson.getAsJsonObject("bin");
        return bin.has("dataform") ? bin.get("dataform").getAsString() : null;
    }

    private GeneralCommandLine buildDefaultCommand(String configuredCliCmd, @NotNull List<String> arguments) {
        return new GeneralCommandLine()
                .withExePath(configuredCliCmd)
                .withParameters(arguments)
                .withWorkDirectory(project.getBasePath());
    }

    private Optional<String> findGitBash() {
        List<Path> candidates = List.of(
                Path.of("C:\\Program Files\\Git\\bin\\bash.exe"),
                Path.of("C:\\Program Files (x86)\\Git\\bin\\bash.exe"),
                Path.of(System.getProperty("user.home"), "AppData", "Local", "Programs", "Git", "bin", "bash.exe")
        );

        return candidates.stream()
                .filter(p -> p.toFile().exists())
                .findFirst()
                .map(p -> p.toFile().getAbsolutePath());
    }

    private GeneralCommandLine buildGitBashCommand(@NotNull Path bashExe,
                                                   @NotNull String pathEnv,
                                                   @NotNull List<String> arguments) {
        String posixPathEnv = DataformPaths.normalize(pathEnv)
                .replaceAll("^([A-Za-z]):", "/$1")
                .toLowerCase(java.util.Locale.ROOT);

        GeneralCommandLine generalCommandLine = new GeneralCommandLine(
                bashExe.toAbsolutePath().toString(),
                "-c",
                "dataform " + String.join(" ", arguments)
        ).withWorkDirectory(project.getBasePath());
        generalCommandLine.getEnvironment().put("PATH", posixPathEnv);
        return generalCommandLine;
    }
}
