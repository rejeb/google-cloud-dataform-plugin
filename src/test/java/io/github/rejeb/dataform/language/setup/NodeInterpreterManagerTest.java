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

import io.github.rejeb.dataform.language.util.NodeJsNpmUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The npm prefix holds the global packages, not always {@code node}: a {@code prefix} set in
 * {@code .npmrc}, or {@code %APPDATA%\npm} on Windows, has no {@code node} executable.
 */
public class NodeInterpreterManagerTest {

    @TempDir
    Path root;

    @Test
    public void nodeComesFromTheInterpreterWhenTheNpmPrefixHasNone() throws IOException {
        Path interpreterBin = nodeDir("interpreter/bin");
        Path globalBin = Files.createDirectories(root.resolve("usr/local/bin"));

        assertEquals(interpreterBin, NodeInterpreterManager.chooseNodeBinDir(interpreterBin, globalBin));
    }

    @Test
    public void theInterpreterWinsWhenBothDirectoriesHoldNode() throws IOException {
        Path interpreterBin = nodeDir("interpreter/bin");
        Path globalBin = nodeDir("prefix/bin");

        assertEquals(interpreterBin, NodeInterpreterManager.chooseNodeBinDir(interpreterBin, globalBin));
    }

    @Test
    public void theNpmPrefixIsUsedWhenTheInterpreterDirectoryHasNoNode() throws IOException {
        Path interpreterBin = Files.createDirectories(root.resolve("moved/bin"));
        Path globalBin = nodeDir("prefix/bin");

        assertEquals(globalBin, NodeInterpreterManager.chooseNodeBinDir(interpreterBin, globalBin));
    }

    @Test
    public void theNpmPrefixIsKeptWhenNoDirectoryHoldsNode() throws IOException {
        Path globalBin = Files.createDirectories(root.resolve("prefix/bin"));

        assertEquals(globalBin, NodeInterpreterManager.chooseNodeBinDir(null, globalBin));
    }

    @Test
    public void theInterpreterIsUsedWithoutAnNpmPrefix() throws IOException {
        Path interpreterBin = nodeDir("interpreter/bin");

        assertEquals(interpreterBin, NodeInterpreterManager.chooseNodeBinDir(interpreterBin, null));
    }

    @Test
    public void nothingIsChosenWithoutAnyDirectory() {
        assertNull(NodeInterpreterManager.chooseNodeBinDir(null, null));
    }

    private Path nodeDir(String relative) throws IOException {
        Path dir = Files.createDirectories(root.resolve(relative));
        Files.createFile(NodeJsNpmUtils.nodeExecutable(dir));
        return dir;
    }
}
