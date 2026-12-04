/*
 * Copyright 2026 ZalmonZhang
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.zai.jmeter.sampler;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.URI;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.apache.jmeter.samplers.gui.AbstractSamplerGui;
import org.apache.jmeter.testelement.TestElement;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/**
 * Swing GUI for {@link XMLTCPSampler}.
 *
 * <p>The layout follows JMeter's own sampler convention: the title panel is
 * followed by a bordered target-server block with its timeout block beside it,
 * then a full-width row of independent option groups. The request editor takes
 * all remaining vertical space and uses the same line-numbered editor component
 * as JMeter's script editors.</p>
 */
public class XMLTCPSamplerGui extends AbstractSamplerGui implements Scrollable {

    private static final long serialVersionUID = 1L;

    private static final String MODE_SHORT_LABEL = "短连接";
    private static final String MODE_LONG_LABEL = "长连接";
    private static final String LENGTH_NONE_LABEL = "不使用";
    private static final String LENGTH_DECIMAL_LABEL = "10 进制";
    private static final String LENGTH_HEX_LABEL = "16 进制";
    private static final String INCLUDE_NO_LABEL = "总长度不包含长度位";
    private static final String INCLUDE_YES_LABEL = "总长度包含长度位";
    private static final String TERM_CRLF_LABEL = "\\r\\n";
    private static final String TERM_LF_LABEL = "\\n";
    private static final String TERM_CR_LABEL = "\\r";
    private static final String TERM_NONE_LABEL = "无";
    private static final String HELP_URL =
            "https://github.com/ZalmonZhang/jmeter-xml-tcp-sampler";

    private JTextField serverField;
    private JTextField portField;
    private JComboBox<String> modeCombo;
    private JTextField connectTimeoutField;
    private JTextField responseTimeoutField;
    private JComboBox<String> lengthModeCombo;
    private JComboBox<String> lengthIncludesCombo;
    private JComboBox<String> lengthDigitsCombo;
    private JComboBox<String> terminatorCombo;
    private JComboBox<String> encodingCombo;
    private JCheckBox saveResponseCheck;
    private RSyntaxTextArea requestArea;

    public XMLTCPSamplerGui() {
        init();
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return orientation == SwingConstants.VERTICAL ? visibleRect.height : visibleRect.width;
    }

    /**
     * Track the viewport width. JMeter places sampler panels inside a scroll
     * pane; without this, restoring a maximized window keeps the old wide
     * layout and leaves a horizontal scroll bar behind.
     */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return true;
    }

    @Override
    public String getLabelResource() {
        return "xml_tcp_sampler_title";
    }

    @Override
    public String getStaticLabel() {
        return "zz - XML TCP Sampler";
    }

    @Override
    public TestElement createTestElement() {
        XMLTCPSampler sampler = new XMLTCPSampler();
        modifyTestElement(sampler);
        return sampler;
    }

    @Override
    public void modifyTestElement(TestElement element) {
        super.modifyTestElement(element);
        XMLTCPSampler sampler = (XMLTCPSampler) element;
        sampler.setProperty(XMLTCPSampler.SERVER, serverField.getText().trim());
        sampler.setProperty(XMLTCPSampler.PORT, portField.getText().trim());
        sampler.setProperty(XMLTCPSampler.CONNECTION_MODE, selectedMode());
        sampler.setProperty(XMLTCPSampler.LENGTH_MODE, selectedLengthMode());
        sampler.setProperty(XMLTCPSampler.LENGTH_DIGITS, selectedDigits());
        sampler.setProperty(XMLTCPSampler.LENGTH_INCLUDES_SELF, selectedIncludesSelf());
        sampler.setProperty(XMLTCPSampler.TERMINATOR, selectedTerminator());
        sampler.setProperty(XMLTCPSampler.REQUEST_ENCODING, selectedText(encodingCombo));
        sampler.setProperty(XMLTCPSampler.CONNECT_TIMEOUT, connectTimeoutField.getText().trim());
        sampler.setProperty(XMLTCPSampler.RESPONSE_TIMEOUT, responseTimeoutField.getText().trim());
        sampler.setProperty(XMLTCPSampler.SAVE_RESPONSE, saveResponseCheck.isSelected());
        sampler.setProperty(XMLTCPSampler.REQUEST, requestArea.getText());
    }

    @Override
    public void configure(TestElement element) {
        super.configure(element);
        XMLTCPSampler sampler = (XMLTCPSampler) element;
        serverField.setText(sampler.getPropertyAsString(XMLTCPSampler.SERVER, "127.0.0.1"));
        portField.setText(sampler.getPropertyAsString(XMLTCPSampler.PORT, "19000"));
        selectMode(sampler.getPropertyAsString(XMLTCPSampler.CONNECTION_MODE));
        selectLengthMode(sampler);
        lengthDigitsCombo.setSelectedItem(digitsLabel(
                sampler.getPropertyAsInt(XMLTCPSampler.LENGTH_DIGITS, 8)));
        selectIncludesSelf(
                sampler.getPropertyAsBoolean(XMLTCPSampler.LENGTH_INCLUDES_SELF, false));
        selectTerminator(
                sampler.getPropertyAsString(XMLTCPSampler.TERMINATOR, XMLTCPSampler.TERM_CRLF));
        encodingCombo.setSelectedItem(
                sampler.getPropertyAsString(XMLTCPSampler.REQUEST_ENCODING, XMLTCPSampler.ENCODING_UTF8));
        connectTimeoutField.setText(
                sampler.getPropertyAsString(XMLTCPSampler.CONNECT_TIMEOUT, "20000"));
        responseTimeoutField.setText(
                sampler.getPropertyAsString(XMLTCPSampler.RESPONSE_TIMEOUT, "60000"));
        saveResponseCheck.setSelected(
                sampler.getPropertyAsBoolean(XMLTCPSampler.SAVE_RESPONSE, false));
        requestArea.setText(sampler.getPropertyAsString(XMLTCPSampler.REQUEST, ""));
        requestArea.setCaretPosition(0);
        updateLengthControls();
    }

    @Override
    public void clearGui() {
        super.clearGui();
        serverField.setText("127.0.0.1");
        portField.setText("19000");
        modeCombo.setSelectedItem(MODE_SHORT_LABEL);
        lengthModeCombo.setSelectedItem(LENGTH_DECIMAL_LABEL);
        lengthDigitsCombo.setSelectedItem("8 位");
        lengthIncludesCombo.setSelectedItem(INCLUDE_NO_LABEL);
        terminatorCombo.setSelectedItem(TERM_CRLF_LABEL);
        encodingCombo.setSelectedItem(XMLTCPSampler.ENCODING_UTF8);
        connectTimeoutField.setText("20000");
        responseTimeoutField.setText("60000");
        saveResponseCheck.setSelected(false);
        requestArea.setText("");
        updateLengthControls();
    }

    private void init() {
        setLayout(new BorderLayout(0, 4));
        setBorder(makeBorder());

        add(makeTitlePanel(), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 6));
        body.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        body.add(connectionPanel(), BorderLayout.NORTH);
        body.add(requestPanel(), BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);
    }

    private JPanel helpPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        panel.setOpaque(false);

        Icon icon = smallInfoIcon();
        if (icon != null) {
            panel.add(new JLabel(icon));
        }
        JLabel link = new JLabel("<html><a href=\"\">Help on this plugin</a></html>");
        link.setForeground(new Color(0x1565C0));
        link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        link.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                openHelp();
            }
        });
        panel.add(link);

        panel.setMaximumSize(panel.getPreferredSize());
        panel.setAlignmentY(Component.CENTER_ALIGNMENT);
        return panel;
    }

    private Icon smallInfoIcon() {
        Icon icon = UIManager.getIcon("OptionPane.informationIcon");
        if (icon instanceof ImageIcon) {
            Image image = ((ImageIcon) icon).getImage()
                    .getScaledInstance(14, 14, Image.SCALE_SMOOTH);
            return new ImageIcon(image);
        }
        return null;
    }

    private void openHelp() {
        try {
            if (!Desktop.isDesktopSupported()) {
                throw new UnsupportedOperationException("desktop is not supported");
            }
            Desktop.getDesktop().browse(URI.create(HELP_URL));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, HELP_URL, "Help on this plugin",
                    JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private JPanel connectionPanel() {
        serverField = new JTextField("127.0.0.1", 14);
        portField = new JTextField("19000", 10);
        modeCombo = new JComboBox<>(new String[] {MODE_SHORT_LABEL, MODE_LONG_LABEL});
        modeCombo.setPrototypeDisplayValue(MODE_SHORT_LABEL);
        connectTimeoutField = new JTextField("20000", 10);
        responseTimeoutField = new JTextField("60000", 10);
        lengthModeCombo = new JComboBox<>(new String[] {
                LENGTH_NONE_LABEL, LENGTH_DECIMAL_LABEL, LENGTH_HEX_LABEL});
        lengthModeCombo.setPrototypeDisplayValue(LENGTH_DECIMAL_LABEL);
        lengthIncludesCombo = new JComboBox<>(new String[] {INCLUDE_NO_LABEL, INCLUDE_YES_LABEL});
        lengthIncludesCombo.setPrototypeDisplayValue(INCLUDE_NO_LABEL);
        lengthDigitsCombo = new JComboBox<>(new String[] {
                "2 位", "3 位", "4 位", "5 位", "6 位", "7 位", "8 位", "9 位",
                "10 位", "11 位", "12 位"});
        lengthDigitsCombo.setSelectedItem("8 位");
        terminatorCombo = new JComboBox<>(new String[] {
                TERM_CRLF_LABEL, TERM_LF_LABEL, TERM_CR_LABEL, TERM_NONE_LABEL});
        terminatorCombo.setPrototypeDisplayValue(TERM_CRLF_LABEL);
        encodingCombo = new JComboBox<>(new String[] {XMLTCPSampler.ENCODING_UTF8, XMLTCPSampler.ENCODING_GBK});
        saveResponseCheck = new JCheckBox("保存 XML 响应到 JTL");

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(serverRow());
        top.add(Box.createVerticalStrut(4));
        top.add(optionsPanel());

        lengthModeCombo.addActionListener(e -> updateLengthControls());
        updateLengthControls();
        return top;
    }

    /**
     * Mirrors JMeter's own TCP sampler: a bordered target-server block with the
     * port on the right, and a separate bordered timeout block beside it.
     */
    private JPanel serverRow() {
        JPanel row = new JPanel(new BorderLayout(5, 0));
        row.add(targetServerPanel(), BorderLayout.CENTER);
        row.add(timeoutPanel(), BorderLayout.EAST);
        return row;
    }

    private JPanel targetServerPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder("目标服务器"));

        addTargetField(panel, 0, modeCombo, 0, GridBagConstraints.NONE);
        addTargetField(panel, 1, new JLabel("域名或IP:"), 0, GridBagConstraints.NONE);
        addTargetField(panel, 2, serverField, 1, GridBagConstraints.HORIZONTAL);
        addTargetField(panel, 3, new JLabel("端口号:"), 0, GridBagConstraints.NONE);
        addTargetField(panel, 4, portField, 0, GridBagConstraints.NONE);
        return panel;
    }

    private static void addTargetField(JPanel panel, int column, Component component,
                                       double weight, int fill) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = column;
        constraints.gridy = 0;
        constraints.weightx = weight;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.fill = fill;
        constraints.insets = new Insets(0, 4, 0, 4);
        panel.add(component, constraints);
    }

    private JPanel timeoutPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("超时（毫秒）"));

        JPanel fields = new JPanel(new GridBagLayout());
        addTargetField(fields, 0, new JLabel("连接:"), 0, GridBagConstraints.NONE);
        addTargetField(fields, 1, connectTimeoutField, 1, GridBagConstraints.HORIZONTAL);
        addTargetField(fields, 2, new JLabel("响应:"), 0, GridBagConstraints.NONE);
        addTargetField(fields, 3, responseTimeoutField, 1, GridBagConstraints.HORIZONTAL);
        panel.add(fields, BorderLayout.CENTER);
        return panel;
    }

    /**
     * Second row: each concern is its own bordered group, and the groups share
     * the full width. Options are self-describing, so they carry no extra
     * prefix label inside the group.
     */
    private JPanel optionsPanel() {
        JPanel panel = new JPanel(new GridBagLayout());

        JPanel lengthGroup = titledGroup("报文长度位");
        addGroupField(lengthGroup, 0, lengthModeCombo, 0.30);
        addGroupField(lengthGroup, 1, lengthIncludesCombo, 0.50);
        addGroupField(lengthGroup, 2, lengthDigitsCombo, 0.20);
        addOptionGroup(panel, lengthGroup, 0, 0.42);

        JPanel terminatorGroup = titledGroup("结束符");
        addGroupField(terminatorGroup, 0, terminatorCombo, 1.0);
        addOptionGroup(panel, terminatorGroup, 1, 0.16);

        JPanel encodingGroup = titledGroup("编码");
        addGroupField(encodingGroup, 0, encodingCombo, 1.0);
        addOptionGroup(panel, encodingGroup, 2, 0.14);

        JPanel resultGroup = titledGroup("结果");
        addGroupField(resultGroup, 0, saveResponseCheck, 1.0);
        addOptionGroup(panel, resultGroup, 3, 0.28);
        return panel;
    }

    private static JPanel titledGroup(String title) {
        JPanel group = new JPanel(new GridBagLayout());
        group.setBorder(BorderFactory.createTitledBorder(title));
        return group;
    }

    private static void addGroupField(JPanel panel, int column, Component component, double weight) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = column;
        constraints.gridy = 0;
        constraints.weightx = weight;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(0, 4, 0, 4);
        panel.add(component, constraints);
    }

    private static void addOptionGroup(JPanel panel, Component group, int column, double weight) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = column;
        constraints.gridy = 0;
        constraints.weightx = weight;
        constraints.weighty = 1;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.fill = GridBagConstraints.BOTH;
        constraints.insets = new Insets(0, 2, 0, 2);
        panel.add(group, constraints);
    }

    private JPanel requestPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.setBorder(BorderFactory.createTitledBorder("请求报文（会自动添加结束符并计算长度）"));

        requestArea = new RSyntaxTextArea(10, 72);
        requestArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_XML);
        requestArea.setAntiAliasingEnabled(true);
        requestArea.setCodeFoldingEnabled(false);
        requestArea.setLineWrap(true);
        requestArea.setWrapStyleWord(false);
        requestArea.setTabSize(2);
        requestArea.setTabsEmulated(true);
        requestArea.setFont(new Font("Monospaced", Font.PLAIN, 13));

        RTextScrollPane scroll = new RTextScrollPane(requestArea, true);
        requestArea.setLineWrap(true);
        requestArea.setWrapStyleWord(false);
        scroll.setLineNumbersEnabled(true);
        scroll.setFoldIndicatorEnabled(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        panel.add(scroll, BorderLayout.CENTER);

        JPanel buttons = new JPanel();
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        JButton format = new JButton("格式化 XML");
        JButton minify = new JButton("去格式化");
        format.addActionListener(e -> transformRequest(true));
        minify.addActionListener(e -> transformRequest(false));
        buttons.add(format);
        buttons.add(Box.createHorizontalStrut(6));
        buttons.add(minify);
        buttons.add(Box.createHorizontalGlue());
        buttons.add(helpPanel());
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private void updateLengthControls() {
        boolean enabled = !LENGTH_NONE_LABEL.equals(selectedText(lengthModeCombo));
        lengthIncludesCombo.setEnabled(enabled);
        lengthDigitsCombo.setEnabled(enabled);
    }

    private String selectedMode() {
        String value = selectedText(modeCombo);
        return MODE_LONG_LABEL.equals(value) || XMLTCPSampler.MODE_LONG.equalsIgnoreCase(value)
                ? XMLTCPSampler.MODE_LONG
                : XMLTCPSampler.MODE_SHORT;
    }

    private void selectMode(String mode) {
        modeCombo.setSelectedItem(XMLTCPSampler.MODE_LONG.equalsIgnoreCase(mode)
                ? MODE_LONG_LABEL
                : MODE_SHORT_LABEL);
    }

    private String selectedLengthMode() {
        String value = selectedText(lengthModeCombo);
        if (LENGTH_NONE_LABEL.equals(value)) {
            return XMLTCPSampler.LENGTH_NONE;
        }
        if (LENGTH_HEX_LABEL.equals(value)) {
            return XMLTCPSampler.LENGTH_HEX;
        }
        return XMLTCPSampler.LENGTH_DECIMAL;
    }

    private void selectLengthMode(XMLTCPSampler sampler) {
        String mode = sampler.getPropertyAsString(XMLTCPSampler.LENGTH_MODE, "").trim();
        if (mode.isEmpty()) {
            mode = sampler.getPropertyAsBoolean(XMLTCPSampler.USE_LENGTH_PREFIX, true)
                    ? XMLTCPSampler.LENGTH_DECIMAL
                    : XMLTCPSampler.LENGTH_NONE;
        }
        if (XMLTCPSampler.LENGTH_NONE.equalsIgnoreCase(mode)) {
            lengthModeCombo.setSelectedItem(LENGTH_NONE_LABEL);
        } else if (XMLTCPSampler.LENGTH_HEX.equalsIgnoreCase(mode)) {
            lengthModeCombo.setSelectedItem(LENGTH_HEX_LABEL);
        } else {
            lengthModeCombo.setSelectedItem(LENGTH_DECIMAL_LABEL);
        }
    }

    private boolean selectedIncludesSelf() {
        return INCLUDE_YES_LABEL.equals(selectedText(lengthIncludesCombo));
    }

    private void selectIncludesSelf(boolean includesSelf) {
        lengthIncludesCombo.setSelectedItem(includesSelf ? INCLUDE_YES_LABEL : INCLUDE_NO_LABEL);
    }

    private int selectedDigits() {
        String value = selectedText(lengthDigitsCombo).replace("位", "").trim();
        return parsePositive(value, 8);
    }

    private static String digitsLabel(int digits) {
        int value = Math.max(2, Math.min(12, digits));
        return value + " 位";
    }

    private String selectedTerminator() {
        String value = selectedText(terminatorCombo);
        if (TERM_LF_LABEL.equals(value)) {
            return XMLTCPSampler.TERM_LF;
        }
        if (TERM_CR_LABEL.equals(value)) {
            return XMLTCPSampler.TERM_CR;
        }
        if (TERM_NONE_LABEL.equals(value)) {
            return XMLTCPSampler.TERM_NONE;
        }
        return XMLTCPSampler.TERM_CRLF;
    }

    private void selectTerminator(String terminator) {
        if (XMLTCPSampler.TERM_LF.equalsIgnoreCase(terminator)) {
            terminatorCombo.setSelectedItem(TERM_LF_LABEL);
        } else if (XMLTCPSampler.TERM_CR.equalsIgnoreCase(terminator)) {
            terminatorCombo.setSelectedItem(TERM_CR_LABEL);
        } else if (XMLTCPSampler.TERM_NONE.equalsIgnoreCase(terminator)) {
            terminatorCombo.setSelectedItem(TERM_NONE_LABEL);
        } else {
            terminatorCombo.setSelectedItem(TERM_CRLF_LABEL);
        }
    }

    private static String selectedText(JComboBox<String> combo) {
        Object value = combo.isEditable() ? combo.getEditor().getItem() : combo.getSelectedItem();
        return value == null ? "" : value.toString().trim();
    }

    private void transformRequest(boolean pretty) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            try {
                factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
                factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            } catch (IllegalArgumentException ignored) {
                // Some JAXP implementations (notably the Xalan bundled with JMeter) do not know these properties.
            }
            Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(requestArea.getText())));
            if (!pretty) {
                stripWhitespace(doc.getDocumentElement());
            }
            TransformerFactory tf = TransformerFactory.newInstance();
            Transformer transformer = tf.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            if (pretty) {
                transformer.setOutputProperty(OutputKeys.INDENT, "yes");
                transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            }
            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(doc), new StreamResult(writer));
            requestArea.setText(stripTrailingWhitespace(writer.toString()));
            requestArea.setCaretPosition(0);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "XML 解析失败：" + ex.getMessage(), "XML TCP Sampler",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Java 8-compatible equivalent of {@code String.stripTrailing()}.
     */
    private static String stripTrailingWhitespace(String value) {
        int end = value.length();
        while (end > 0 && Character.isWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(0, end);
    }

    private static void stripWhitespace(Node node) {
        for (Node child = node.getFirstChild(); child != null; ) {
            Node next = child.getNextSibling();
            if (child.getNodeType() == Node.TEXT_NODE && child.getTextContent().trim().isEmpty()) {
                node.removeChild(child);
            } else {
                stripWhitespace(child);
            }
            child = next;
        }
    }

    private static int parsePositive(String text, int fallback) {
        try {
            int v = Integer.parseInt(text.trim());
            return v > 0 ? v : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}