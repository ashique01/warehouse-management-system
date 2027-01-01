package com.wms.ui.swing.dialog;

import com.wms.model.inventory.Product;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;

public final class ProductDialog extends JDialog {

    private final JTextField idField = new JTextField(22);
    private final JTextField nameField = new JTextField(22);
    private final JTextField categoryField = new JTextField(22);
    private final JTextField priceField = new JTextField(22);
    private final JSpinner reorderSpinner =
            new JSpinner(new SpinnerNumberModel(5, 0, 1_000_000, 1));

    private Product result;

    private ProductDialog(Window owner, Product existing) {
        super(owner, existing == null ? "Add Product" : "Edit Product",
                ModalityType.APPLICATION_MODAL);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        idField.setEditable(existing == null);

        if (existing != null) {
            idField.setText(existing.getId());
            nameField.setText(existing.getName());
            categoryField.setText(existing.getCategory());
            priceField.setText(existing.getUnitPrice().toPlainString());
            reorderSpinner.setValue(existing.getReorderLevel());
        }

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBackground(Theme.SURFACE);
        fields.setBorder(BorderFactory.createEmptyBorder(20, 22, 12, 22));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(7, 5, 7, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addField(fields, gbc, 0, "Product ID", idField);
        addField(fields, gbc, 1, "Product name", nameField);
        addField(fields, gbc, 2, "Category", categoryField);
        addField(fields, gbc, 3, "Unit price", priceField);
        addField(fields, gbc, 4, "Reorder level", reorderSpinner);

        JLabel note = new JLabel(
                existing == null
                        ? "Initial stock will be added separately using Receive Stock."
                        : "Current stock quantity is not changed by editing details."
        );
        note.setForeground(Theme.TEXT_MUTED);
        note.setFont(Theme.FONT);

        JButton cancel = new JButton("Cancel");
        JButton save = new JButton(existing == null ? "Add Product" : "Save Changes");

        cancel.addActionListener(event -> dispose());
        save.addActionListener(event -> save(existing));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.setBackground(Theme.SURFACE);
        buttons.add(cancel);
        buttons.add(save);

        JPanel footer = new JPanel(new BorderLayout(8, 8));
        footer.setBackground(Theme.SURFACE);
        footer.setBorder(BorderFactory.createEmptyBorder(0, 22, 18, 22));
        footer.add(note, BorderLayout.CENTER);
        footer.add(buttons, BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(fields, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void addField(
            JPanel panel,
            GridBagConstraints gbc,
            int row,
            String label,
            JComponent component
    ) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.weightx = 0;
        panel.add(new JLabel(label), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(component, gbc);
    }

    private void save(Product existing) {
        try {
            String id = idField.getText().trim();
            String name = nameField.getText().trim();
            String category = categoryField.getText().trim();
            BigDecimal price = new BigDecimal(priceField.getText().trim());
            int reorderLevel = (Integer) reorderSpinner.getValue();

            int quantity = existing == null ? 0 : existing.getQuantity();

            result = new Product(
                    id, name, category, price, quantity, reorderLevel
            );

            if (existing != null && !existing.isActive()) {
                result = result.withActiveStatus(false);
            }

            dispose();

        } catch (NumberFormatException exception) {
            showValidationError("Enter a valid unit price.");
        } catch (IllegalArgumentException | NullPointerException exception) {
            showValidationError(exception.getMessage());
        }
    }

    private void showValidationError(String message) {
        JOptionPane.showMessageDialog(
                this,
                message == null ? "Please check the entered values." : message,
                "Invalid Product Details",
                JOptionPane.WARNING_MESSAGE
        );
    }

    public static Product showDialog(Window owner, Product existing) {
        ProductDialog dialog = new ProductDialog(owner, existing);
        dialog.setVisible(true);
        return dialog.result;
    }
}