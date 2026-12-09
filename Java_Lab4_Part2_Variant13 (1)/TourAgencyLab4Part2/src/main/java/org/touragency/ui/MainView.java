package org.touragency.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.touragency.model.Option;
import org.touragency.model.Subscription;

import java.util.LinkedHashMap;
import java.util.Map;

public class MainView {
    final TableView<Subscription> table = new TableView<>();
    final TextField paymentEmail = new TextField();
    final TextField depositAmount = new TextField();
    final Button pay = new Button("Провести оплату");
    final Button deposit = new Button("Пополнить баланс");
    final TextField email = new TextField();
    final TextField phone = new TextField();
    final TextField owner = new TextField();
    final TextField basePrice = new TextField();
    final TextField licenses = new TextField("1");
    final ComboBox<String> type = new ComboBox<>();
    final ComboBox<String> plan = new ComboBox<>();
    final Map<CheckBox, Option> options = new LinkedHashMap<>();
    final Button register = new Button("Зарегистрировать");
    final Label clients = new Label("Активных клиентов: —");
    final Label revenue = new Label("Прогнозируемая выручка: —");
    private final Stage stage;

    public MainView(Stage stage) {
        this.stage = stage;
        var title = new Label("Tour Agency · Панель администратора");
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");
        paymentEmail.setPromptText("Email клиента");
        paymentEmail.setPrefColumnCount(20);
        depositAmount.setPromptText("Сумма, руб.");
        depositAmount.setPrefColumnCount(8);
        var payments = new HBox(8, paymentEmail, depositAmount, deposit, pay);
        payments.setAlignment(Pos.CENTER_LEFT);
        var header = new VBox(10, title, payments);
        table.setPlaceholder(new Label("Подписок пока нет"));

        var form = new VBox(8, new Label("Новая подписка"),
                field("Email клиента", email), field("Телефон", phone),
                field("Владелец / компания", owner), field("Тип подписки", type),
                field("Тариф", plan), field("Базовая стоимость, руб.", basePrice),
                field("Количество лицензий", licenses), new Label("Дополнительные услуги"));
        phone.setPromptText("+79990000000");
        addOption(form, "Travel Insurance", 1500);
        addOption(form, "Airport Transfer", 2000);
        addOption(form, "Premium Support", 1000);
        form.getChildren().add(register);
        form.setPadding(new Insets(10));
        var formPane = new ScrollPane(form);
        formPane.setFitToWidth(true);
        formPane.setPrefWidth(260);
        var stats = new HBox(24, clients, revenue);

        var root = new BorderPane(table, header, formPane, stats, null);
        root.setPadding(new Insets(16));
        BorderPane.setMargin(header, new Insets(0, 0, 14, 0));
        BorderPane.setMargin(formPane, new Insets(0, 0, 0, 12));
        BorderPane.setMargin(stats, new Insets(12, 0, 0, 0));
        stage.setTitle("Tour Agency · Управление подписками");
        stage.setScene(new Scene(root, 1240, 690));
        stage.setMinWidth(690);
        stage.setMinHeight(430);
    }

    private VBox field(String name, javafx.scene.control.Control control) {
        var label = new Label(name);
        label.setLabelFor(control);
        control.setMaxWidth(Double.MAX_VALUE);
        return new VBox(3, label, control);
    }

    private void addOption(VBox form, String name, int price) {
        var checkbox = new CheckBox(name + " (+" + price + " руб.)");
        options.put(checkbox, new Option(name, price));
        form.getChildren().add(checkbox);
    }

    public void showError(String message) {
        showAlert(Alert.AlertType.ERROR, "Ошибка", message);
    }

    void showAlert(Alert.AlertType type, String title, String message) {
        var alert = new Alert(type);
        alert.initOwner(stage);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
