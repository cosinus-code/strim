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

package org.cosinus.strim.google.drive;

import org.cosinus.stream.FlatStreamingStrategy;
import org.cosinus.stream.StreamingStrategy;
import org.cosinus.strim.api.ParentStreamer;
import org.cosinus.strim.api.Streamer;
import org.cosinus.strim.api.StreamerFilter;
import org.cosinus.strim.api.meta.MainStreamer;
import org.cosinus.strim.api.meta.RootStreamer;
import org.cosinus.strim.api.value.TranslatableName;
import org.cosinus.strim.google.drive.connection.GoogleDriveUsersProvider;
import org.cosinus.strim.google.drive.model.GoogleDriveShareHandler;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static java.util.Optional.ofNullable;
import static java.util.function.Predicate.not;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;
import static org.cosinus.strim.google.drive.GoogleDriveSharesStreamer.SHARES;
import static org.cosinus.swing.image.icon.IconProvider.ICON_GOOGLE_DRIVE;

@RootStreamer("Google Drive")
@GoogleDriveComponent
public class GoogleDriveMainStreamer extends MainStreamer<ParentStreamer<? extends GoogleDriveStreamer<?>>> {

    public static final String DRIVE_PROTOCOL = "drive://";

    public static final String GMAIL_DOMAIN = "@gmail.com";

    private static final Pattern GOOGLE_ACCOUNT_ID_PATTERN = Pattern.compile("^[^@\\s/\\\\]+@[^@\\s/\\\\]+\\.[^@\\s/\\\\]+$");

    private final GoogleDriveUsersProvider googleDriveUsersProvider;

    private final GoogleDriveShareHandler googleDriveShareHandler;

    private final GoogleDriveSharesStreamer googleDriveSharesStreamer;

    private List<TranslatableName> detailNames;

    public GoogleDriveMainStreamer(final GoogleDriveUsersProvider googleDriveUsersProvider,
                                   final GoogleDriveShareHandler shareProvider) {
        this.googleDriveUsersProvider = googleDriveUsersProvider;
        this.googleDriveShareHandler = shareProvider;
        this.googleDriveSharesStreamer = new GoogleDriveSharesStreamer(this, shareProvider);
    }

    @Override
    public Stream<ParentStreamer<? extends GoogleDriveStreamer<?>>> stream() {
        return concat(
            streamGoogleDriveUsers(),
            Stream.of(googleDriveSharesStreamer)
        );
    }

    @Override
    public Stream<ParentStreamer<? extends GoogleDriveStreamer<?>>> flatStream(final FlatStreamingStrategy flatStreamingStrategy,
                                                                               final StreamingStrategy streamingStrategy,
                                                                               final StreamerFilter streamerFilter) {
        return streamGoogleDriveUsers()
            .filter(streamerFilter)
            .map(GoogleDriveUserStreamer.class::cast);
    }

    public Stream<GoogleDriveUserStreamer> streamGoogleDriveUsers() {
        return googleDriveUsersProvider.getGoogleDriveUserIds()
            .stream()
            .map(GoogleDriveUserStreamer::new);
    }

    @Override
    public boolean canUpdate() {
        return true;
    }

    /**
     * Create and save a new google drive user streamer.
     * <p>
     * The google account id is the last name of the path, like "user" or "user@gmail.com".
     * An account id without domain is considered a gmail account.
     * The user is saved in "[application home]/google/tokens",
     * and the google authorization is requested at the first connection.
     *
     * @param path   the path ending with the google account id
     * @param parent not used, as a google drive user is always a parent
     * @return the google drive user streamer, or null if the path doesn't end with a valid google account id
     */
    @Override
    public GoogleDriveUserStreamer create(Path path, boolean parent) {
        return ofNullable(path)
            .map(Path::getFileName)
            .map(Path::toString)
            .flatMap(this::googleAccountId)
            .map(this::saveGoogleDriveUser)
            .map(GoogleDriveUserStreamer::new)
            .orElse(null);
    }

    /**
     * Delete a google drive user, together with its stored google credentials
     * and the shares opened by the user.
     *
     * @param userId the google account id, like "user@gmail.com"
     * @return true if the user was deleted, false if the user doesn't exist
     */
    public boolean deleteGoogleDriveUser(String userId) {
        boolean deleted = googleDriveUsersProvider.deleteGoogleDriveUser(userId);
        if (deleted) {
            googleDriveShareHandler.deleteGoogleDriveShares(userId);
        }
        return deleted;
    }

    private String saveGoogleDriveUser(String userId) {
        return googleDriveUsersProvider.existGoogleDriveUser(userId) ?
            userId :
            googleDriveUsersProvider.saveGoogleDriveUser(userId);
    }

    /**
     * Get the google account id from a name like "user" or "user@gmail.com".
     *
     * @param name the name
     * @return the google account id, or {@link Optional#empty()} if the name is not a valid google account id
     */
    protected Optional<String> googleAccountId(String name) {
        return ofNullable(name)
            .map(String::trim)
            .map(String::toLowerCase)
            .filter(not(String::isEmpty))
            .filter(not(SHARES.toLowerCase()::equals))
            .map(accountId -> accountId.contains("@") ? accountId : accountId + GMAIL_DOMAIN)
            .filter(accountId -> GOOGLE_ACCOUNT_ID_PATTERN.matcher(accountId).matches());
    }

    @Override
    public String getIconName() {
        return ICON_GOOGLE_DRIVE;
    }

    @Override
    public String getProtocol() {
        return DRIVE_PROTOCOL;
    }

    @Override
    public boolean isCompatible(String urlPath) {
        return urlPath.startsWith(getProtocol()) ||
            googleDriveSharesStreamer.sharedFolderId(urlPath).isPresent();
    }

    @Override
    public Optional<Streamer<?>> findByUrlPath(String urlPath) {
        return googleDriveSharesStreamer.sharedFolderId(urlPath)
            .flatMap(googleDriveSharesStreamer::findOrCreateShare)
            .or(() -> super.findByUrlPath(urlPath));
    }

    @Override
    public Optional<Streamer<?>> findByPath(Path path) {
        if (path.startsWith(SHARES)) {
            if (path.equals(googleDriveSharesStreamer.getPath())) {
                return Optional.of(googleDriveSharesStreamer);
            }

            AtomicReference<Streamer<?>> streamer = new AtomicReference<>(googleDriveSharesStreamer);
            range(1, path.getNameCount())
                .mapToObj(path::getName)
                .map(Object::toString)
                .forEach(name -> streamer.set(
                    ofNullable(streamer.get())
                        .map(Streamer::stream)
                        .orElseGet(Stream::empty)
                        .filter(Streamer.class::isInstance)
                        .map(Streamer.class::cast)
                        .filter(child -> child.getName().equals(name))
                        .findFirst()
                        .orElse(null)));
            return ofNullable(streamer.get());
        }

        return googleDriveUsersProvider.getGoogleDriveUserIds()
            .stream()
            .filter(path::startsWith)
            .findFirst()
            .map(GoogleDriveUserStreamer::new)
            .map(googleDriveUserStreamer -> path.getNameCount() > 1 ?
                googleDriveUserStreamer
                    .getFromRemote(connection -> connection.findFileByPath(path))
                    .map(file -> googleDriveUserStreamer.createFromRemoteFileWithPath(file, path))
                    .orElse(null) :
                googleDriveUserStreamer);
    }

    @Override
    public List<TranslatableName> detailNames() {
        return detailNames;
    }

    @Override
    public void init() {
        detailNames = TranslatableName.translatableNames(
            DETAIL_KEY_NAME,
            DETAIL_KEY_FREE_MEMORY,
            DETAIL_KEY_TOTAL_MEMORY
        );
    }
}
