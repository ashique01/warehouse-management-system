package com.wms.ui.swing.dialog;

import com.wms.model.inventory.Product;
import com.wms.ui.swing.theme.Theme;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public final class StockTransactionDialog extends JDialog {

    public record TransactionInput(
            String productId,
            int quantity,
            String reference
    ) {}

    private final JComboBox<Product> productCombo = new JComboBox<>();
    private final JSpinner quantitySpinner =
            new JSpinner(new SpinnerNumberModel(1, 1, 1_000_000, 1));
    private final JTextField referenceField =
            new JTextField("Manual stock movement", 22);

    private TransactionInput result;

    private StockTransactionDialog(
            Window owner,
            List<Product> products,
            String transactionType
    ) {
        super(owner, transactionType + " Stock", ModalityType.APPLICATION_MODAL);

        products.stream()
                .filter(Product::isActive)
                .sorted(java.util.Comparator.comparing(Product::getName))
                .forEach(productCombo::addItem);

        productCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list,
                    Object value,
                    int index,
                    boolean selected,
                    boolean focused
            ) {
                super.getListCellRendererComponent(
                        list, value, index, selected, focused
                );

                if (value instanceof Product product) {
                    setText(product.getName() + "  ("
                            + product.getId() + ") — Available: "
                            + product.getQuantity());
                }

                return this;
            }
        });

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setBackground(Theme.SURFACE);
        fields.setBorder(BorderFactory.createEmptyBorder(20, 22, 15, 22));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 5, 8, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addField(fields, gbc, 0, "Product", productCombo);
        addField(fields, gbc, 1, "Quantity", quantitySpinner);
        addField(fields, gbc, 2, "Reference / Notes", referenceField);

        JButton cancel = new JButton("Cancel");
        JButton confirm = new JButton(transactionType + " Stock");

        cancel.addActionListener(event -> dispose());
        confirm.addActionListener(event -> submit());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.setBackground(Theme.SURFACE);
        buttons.add(cancel);
        buttons.add(confirm);

        setLayout(new BorderLayout());
        add(fields, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);

        buttons.setBorder(BorderFactory.createEmptyBorder(0, 10, 15, 18));

        setResizable(false);
        pack();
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

    private void submit() {
        Product selected = (Product) productCombo.getSelectedItem();

        if (selected == null) {
            JOptionPane.showMessageDialog(
                    this,
                    "There are no active products available.",
                    "No Products",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        String reference = referenceField.getText().trim();

        if (reference.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "A reference or note is required.",
                    "Validation",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        result = new TransactionInput(
                selected.getId(),
                (Integer) quantitySpinner.getValue(),
                reference
        );

        dispose();
    }

    public static TransactionInput showDialog(
            Window owner,
            List<Product> products,
            String transactionType
    ) {
        StockTransactionDialog dialog =
                new StockTransactionDialog(owner, products, transactionType);

        dialog.setVisible(true);
        return dialog.result;
    }
}