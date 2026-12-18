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

package org.cosinus.strim.strava;

import lombok.Getter;
import org.cosinus.strim.api.meta.MainStreamer;
import org.cosinus.strim.api.meta.RootStreamer;
import org.cosinus.strim.api.value.TranslatableName;
import org.cosinus.swing.resource.FilesystemResourceResolver;
import org.cosinus.swing.security.AuthorizedClient;
import org.cosinus.swing.security.LocalStorageOAuth2AuthorizedClientService;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static java.util.Optional.ofNullable;
import static java.util.function.Predicate.not;
import static org.cosinus.strim.strava.StravaUserStreamer.*;
import static org.cosinus.strim.strava.client.StravaClient.STRAVA_CLIENT_ID;

@Getter
@RootStreamer("Strava")
@StravaComponent
public class StravaMainStreamer extends MainStreamer<StravaUserStreamer> {

    public static final String STRAVA_PROTOCOL = "strava://";

    public static final String STRAVA_ICON_NAME = "strava";

    public static final String ATHLETE = "athlete";

    private static final Pattern STRAVA_USERNAME_PATTERN = Pattern.compile("^[^\\s/\\\\]+$");

    private final LocalStorageOAuth2AuthorizedClientService localStorageOAuth2AuthorizedClientService;

    private final FilesystemResourceResolver resourceResolver;

    protected List<TranslatableName> detailNames;

    public StravaMainStreamer(
        final LocalStorageOAuth2AuthorizedClientService localStorageOAuth2AuthorizedClientService,
        final FilesystemResourceResolver resourceResolver) {

        this.localStorageOAuth2AuthorizedClientService = localStorageOAuth2AuthorizedClientService;
        this.resourceResolver = resourceResolver;
    }

    @Override
    public Stream<StravaUserStreamer> stream() {
        return localStorageOAuth2AuthorizedClientService.getAuthorizedClientsMap(STRAVA_CLIENT_ID)
            .entrySet()
            .stream()
            .map(entry -> new StravaUserStreamer(
                entry.getKey(),
                ofNullable(entry.getValue())
                    .map(AuthorizedClient::getDetails)
                    .map(details -> details.get(ATHLETE))
                    .filter(details -> details instanceof Map)
                    .map(details -> (Map<String, Object>) details)
                    .orElseGet(HashMap::new)));
    }

    @Override
    public boolean canUpdate() {
        return true;
    }

    /**
     * Create a strava user streamer.
     * <p>
     * The strava username is the last name of the path.
     *
     * @param path   the path ending with the strava username
     * @param parent not used, as a strava user is always a parent
     * @return the strava user streamer, or null if the path doesn't end with a valid strava username
     * @see #create(String)
     */
    @Override
    public StravaUserStreamer create(Path path, boolean parent) {
        return ofNullable(path)
            .map(Path::getFileName)
            .map(Path::toString)
            .map(this::create)
            .orElse(null);
    }

    /**
     * Create a strava user streamer for the given strava username.
     * <p>
     * If the user is already authorized, the existing user streamer is returned.
     * Otherwise, a new user streamer is created, and the strava authorization
     * is requested when the streamer is saved (or at its first connection).
     *
     * @param userName the strava username
     * @return the strava user streamer, or null if the username is not valid
     */
    public StravaUserStreamer create(String userName) {
        return stravaUserName(userName)
            .map(name -> stream()
                .filter(user -> user.getName().equals(name))
                .findFirst()
                .orElseGet(() -> new StravaUserStreamer(name, new HashMap<>())))
            .orElse(null);
    }

    /**
     * Get the strava username from a name, as typed by the user.
     *
     * @param name the name
     * @return the strava username, or {@link Optional#empty()} if the name is not a valid strava username
     */
    protected Optional<String> stravaUserName(String name) {
        return ofNullable(name)
            .map(String::trim)
            .filter(not(String::isEmpty))
            .filter(userName -> STRAVA_USERNAME_PATTERN.matcher(userName).matches());
    }

    @Override
    public String getProtocol() {
        return STRAVA_PROTOCOL;
    }

    @Override
    public String getIconName() {
        return STRAVA_ICON_NAME;
    }

    @Override
    public List<TranslatableName> detailNames() {
        if (detailNames == null) {
            detailNames = TranslatableName.translatableNames(
                USERNAME,
                FIRST_NAME,
                LAST_NAME,
                CITY,
                COUNTRY
            );
        }
        return detailNames;
    }
}
