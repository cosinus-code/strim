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

package org.cosinus.strim.ui.view;

import org.cosinus.strim.api.Streamer;
import org.cosinus.strim.file.FileMainStreamer;
import org.cosinus.strim.ui.view.table.grid.GridViewCreator;
import org.cosinus.swing.file.DiskMonitorController;
import org.cosinus.swing.file.api.DiskEvent;
import org.cosinus.swing.file.api.DiskEventListener;
import org.cosinus.swing.preference.Preference;
import org.cosinus.swing.preference.Preferences;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;

import static java.util.Arrays.stream;
import static java.util.Optional.ofNullable;
import static java.util.function.Function.identity;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toMap;
import static org.cosinus.strim.api.ParentStreamer.FOLDER_VIEW_ID;
import static org.cosinus.strim.ui.preference.StreamerPreferences.LEFT_VIEW;
import static org.cosinus.strim.ui.preference.StreamerPreferences.RIGHT_VIEW;
import static org.cosinus.strim.ui.view.PanelLocation.LEFT;

/**
 * Handler for data views
 */
@Component
public class StreamerViewHandler implements DiskEventListener {

    private PanelLocation currentLocation;

    private final Map<PanelLocation, StreamerPanel> panelsMap = new HashMap<>();

    private final Preferences preferences;

    private final Map<String, StreamerViewCreator> streamerViewCreatorsMap;

    private final StreamerViewCreator defaultStreamerViewCreator;

    private final ViewsMap viewsMap;

    private final Map<PanelLocation, String> preferredViewNames;

    public StreamerViewHandler(final Preferences preferences,
                               final Set<StreamerViewCreator> streamerViewCreators,
                               final GridViewCreator defaultStreamerViewCreator,
                               final ViewsMapProvider viewsMapProvider,
                               @Autowired(required = false)
                               final DiskMonitorController diskMonitorController) {
        this.preferences = preferences;
        this.streamerViewCreatorsMap = streamerViewCreators
            .stream()
            .collect(toMap(StreamerViewCreator::getViewName, identity()));
        this.defaultStreamerViewCreator = defaultStreamerViewCreator;
        //this.currentLocation = preferences.booleanPreference(SHOW_LEFT_VIEW) ? LEFT : RIGHT;
        this.viewsMap = viewsMapProvider
            .getViewsMap()
            .orElseGet(ViewsMap::new);
        this.preferredViewNames = new HashMap<>();
        if (diskMonitorController != null) {
            diskMonitorController.register(this);
        }
    }

    public PanelLocation getCurrentLocation() {
        return currentLocation;
    }

    public void setCurrentLocation(PanelLocation currentLocation) {
        if (this.currentLocation != currentLocation) {
            this.currentLocation = currentLocation;
            setActiveView(currentLocation);
        }
    }

    public StreamerView<?> getCurrentView() {
        return getView(currentLocation)
            .orElse(null);
    }

    private void setActiveView(PanelLocation currentLocation) {
        panelsMap.forEach((location, panel) -> ofNullable(panel.getView())
            .ifPresent(view -> view.setActive(location == currentLocation)));
    }

    public <T> StreamerView<T> createStreamerView(PanelLocation location, String streamerViewName) {
        Optional<String> resolvedViewName = ofNullable(streamerViewName)
            .filter(viewName -> !viewName.equals(FOLDER_VIEW_ID))
            .or(() -> getPreferredViewName(location));

        return resolvedViewName
            .map(streamerViewCreatorsMap::get)
            //TODO: to avoid cast
            .map(streamerViewCreator -> (StreamerView<T>) streamerViewCreator.createStreamerView(location))
            .orElseGet(() -> (StreamerView<T>) defaultStreamerViewCreator.createStreamerView(location));
    }

    public <T> void setView(PanelLocation location, final StreamerView<T> view) {
        getPanel(location)
            .ifPresent(panel -> panel.setView(view));
    }

    public Optional<String> getPreferredViewName(PanelLocation location) {
        return ofNullable(preferredViewNames.get(location))
            .or(() -> preferences.findPreference(LEFT == location ? LEFT_VIEW : RIGHT_VIEW)
                .map(Preference::getRealValue)
                .map(Object::toString));
    }

    public void setPreferredViewName(PanelLocation location, String preferredViewNames) {
        this.preferredViewNames.put(location, preferredViewNames);
    }

    public StreamerPanel createStreamerPanel(PanelLocation location) {
        StreamerPanel panel = new StreamerPanel();
        panelsMap.put(location, panel);
        panel.initComponents();
        return panel;
    }

    public Collection<StreamerPanel> getPanels() {
        return panelsMap.values();
    }

    public Optional<StreamerView> getView(PanelLocation location) {
        return getPanel(location)
            .map(StreamerPanel::getView);
    }

    public Optional<StreamerPanel> getPanel(PanelLocation location) {
        return ofNullable(panelsMap.get(location));
    }

    public StreamerView getOppositeView() {
        return panelsMap.keySet()
            .stream()
            .filter(location -> location != currentLocation)
            .findFirst()
            .map(panelsMap::get)
            .map(StreamerPanel::getView)
            .orElseThrow(() -> new RuntimeException("Cannot find the opposite view"));
    }

    public <T> List<String> getAvailableViewNames(Streamer<T> streamer) {
        return ofNullable(streamer.getViewId())
            .map(viewsMap::get)
            .orElseGet(Collections::emptyList);
    }

    public void reloadCurrentView() {
        getCurrentView().reload();
    }

    public void reloadOppositeView() {
        getOppositeView().reload();
    }

    public void reloadViews() {
        reloadCurrentView();
        reloadOppositeView();
    }

    public void ensureFocusOnCurrentView(PanelLocation location) {
        getPanel(location)
            .map(StreamerPanel::getView)
            .filter(not(StreamerView::hasFocus))
            .ifPresent(StreamerView::requestFocus);
    }

    @Override
    public void onDiskEvent(DiskEvent diskEvent) {
        stream(PanelLocation.values())
            .map(this::getView)
            .filter(Optional::isPresent)
            .map(Optional::get)
            .filter(view -> view.getParentStreamer() instanceof FileMainStreamer)
            .forEach(StreamerView::reload);
    }
}
