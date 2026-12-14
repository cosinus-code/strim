/*
 * Copyright 2025 Cosinus Software
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */

package org.cosinus.strim.google.drive.connection;

import org.cosinus.strim.api.error.StrimException;
import org.cosinus.strim.google.drive.GoogleDriveComponent;
import org.cosinus.swing.file.FileHandler;
import org.cosinus.swing.resource.FilesystemResourceResolver;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import static org.cosinus.strim.google.drive.connection.GoogleDriveConnectionFactory.GOOGLE_TOKENS_RESOURCES;

@GoogleDriveComponent
public class GoogleDriveUsersProvider {

    @Autowired
    private FileHandler fileHandler;

    private final FilesystemResourceResolver resourceResolver;

    protected GoogleDriveUsersProvider(final FilesystemResourceResolver resourceResolver) {
        this.resourceResolver = resourceResolver;
    }

    public List<String> getGoogleDriveUserIds() {
        return resourceResolver
            .resolveResources(GOOGLE_TOKENS_RESOURCES, "")
            .toList();
    }

    public boolean existGoogleDriveUser(String userId) {
        return getGoogleDriveUserIds().contains(userId);
    }

    /**
     * Save a new google drive user, by creating its folder in "[application home]/google/tokens".
     * <p>
     * The google credentials of the user are stored in that folder at the first connection.
     *
     * @param userId the google account id, like "user@gmail.com"
     * @return the user id
     */
    public String saveGoogleDriveUser(String userId) {
        Path userTokensFolder = resourceResolver
            .resolveResourcePath(GOOGLE_TOKENS_RESOURCES, userId)
            .orElseThrow(() -> new StrimException("Cannot locate google tokens folder for user: " + userId));

        fileHandler.createDirectories(userTokensFolder.getParent());
        if (!fileHandler.exists(userTokensFolder)) {
            try {
                fileHandler.createDirectory(userTokensFolder, "rwx------");
            } catch (UnsupportedOperationException ex) {
                fileHandler.createDirectory(userTokensFolder);
            }
        }
        return userId;
    }

    /**
     * Delete a google drive user, by deleting its folder from "[application home]/google/tokens",
     * together with the stored google credentials.
     *
     * @param userId the google account id, like "user@gmail.com"
     * @return true if the user was deleted, false if the user doesn't exist
     */
    public boolean deleteGoogleDriveUser(String userId) {
        if (!existGoogleDriveUser(userId)) {
            return false;
        }
        Path userTokensFolder = resourceResolver
            .resolveResourcePath(GOOGLE_TOKENS_RESOURCES, userId)
            .orElseThrow(() -> new StrimException("Cannot locate google tokens folder for user: " + userId));
        try (Stream<Path> paths = Files.walk(userTokensFolder)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
            return true;
        } catch (IOException ex) {
            throw new StrimException(ex, "Failed to delete Google Drive user: " + userId);
        }
    }
}
