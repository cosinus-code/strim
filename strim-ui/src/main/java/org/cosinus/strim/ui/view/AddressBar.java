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

import org.cosinus.swing.action.ActionController;
import org.cosinus.swing.form.Panel;
import org.cosinus.swing.form.control.SimpleButton;
import org.cosinus.swing.form.control.TextField;
import org.cosinus.swing.layout.SpringGridLayout;
import org.cosinus.swing.ui.ApplicationUIHandler;
import org.springframework.stereotype.Component;

import java.awt.*;

import static org.cosinus.strim.ui.action.FindAndLoadStreamerAction.findAndLoadStreamer;
import static org.cosinus.strim.ui.action.GoBackInHistoryAction.GO_BACK_IN_HISTORY_ACTION;
import static org.cosinus.strim.ui.action.GoForwardInHistoryAction.GO_FORWARD_IN_HISTORY_ACTION;
import static org.cosinus.strim.ui.action.GoToParentStreamerAction.GO_TO_PARENT_ACTION;
import static org.cosinus.swing.border.Borders.emptyBorder;
import static org.cosinus.swing.image.icon.IconProvider.ICON_BACK;
import static org.cosinus.swing.image.icon.IconProvider.ICON_NEXT;
import static org.cosinus.swing.image.icon.IconProvider.ICON_UP;

@Component
public class AddressBar extends Panel {

    private final ApplicationUIHandler uiHandler;

    private final ActionController actionController;

    private TextField addressField;

    private Panel addressPanel;

    private SimpleButton backButton;

    private SimpleButton nextButton;

    private SimpleButton upButton;

    public AddressBar(final ApplicationUIHandler uiHandler,
                      final ActionController actionController) {
        this.uiHandler = uiHandler;
        this.actionController = actionController;
    }

    @Override
    public void initComponents() {
        // the components are initialized again when the application frame is reloaded:
        // keep the current address
        String address = addressField != null ? addressField.getText() : null;
        addressField = new TextField();
        if (address != null) {
            addressField.setText(address);
        }

        backButton = new SimpleButton(ICON_BACK, "<");
        nextButton = new SimpleButton(ICON_NEXT, ">");
        upButton = new SimpleButton(ICON_UP, "Λ");

        backButton.addAction(() -> actionController.runAction(GO_BACK_IN_HISTORY_ACTION));
        nextButton.addAction(() -> actionController.runAction(GO_FORWARD_IN_HISTORY_ACTION));
        upButton.addAction(() -> actionController.runAction(GO_TO_PARENT_ACTION));

        addressField.addActionListener(event -> findAndLoadStreamer(addressField::getText).run());

        SpringGridLayout layout = new SpringGridLayout(this, 1, 4, 1, 3, 1, 3);

        addressPanel = new Panel(new BorderLayout());
        addressPanel.add(addressField);

        removeAll();
        setLayout(layout);
        add(backButton);
        add(nextButton);
        add(upButton);
        add(addressPanel);

        layout.pack();
    }

    public void setAddress(String address) {
        addressField.setText(address);
    }

    @Override
    public void updateForm() {
        super.updateForm();

        setOpaque(true);
        setBackground(uiHandler.getControlColor());

        Dimension addressDimension = new Dimension(32, 32);
        backButton.setPreferredSize(addressDimension);
        nextButton.setPreferredSize(addressDimension);
        upButton.setPreferredSize(addressDimension);

        backButton.setFocusable(false);
        nextButton.setFocusable(false);
        upButton.setFocusable(false);

        addressPanel.setPreferredSize(addressDimension);
        addressPanel.setBorder(emptyBorder(2, 1, 2, 3));
    }
}
