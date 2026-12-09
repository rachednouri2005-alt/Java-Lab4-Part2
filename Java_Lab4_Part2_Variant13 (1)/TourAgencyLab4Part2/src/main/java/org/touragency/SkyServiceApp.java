package org.touragency;

import javafx.application.Application;
import javafx.stage.Stage;
import org.touragency.billing.Billing;
import org.touragency.exception.DataAccessException;
import org.touragency.repository.SubscriptionRepository;
import org.touragency.service.impl.EmailNotificationService;
import org.touragency.ui.MainController;
import org.touragency.ui.MainView;

public class SkyServiceApp extends Application {
    private Billing billing;
    private DataAccessException startupError;

    @Override
    public void init() {
        var repository = new SubscriptionRepository("jdbc:h2:./data/skyservice_db");
        try {
            repository.initDatabase();
            billing = new Billing(new EmailNotificationService(), repository);
        } catch (DataAccessException e) {
            startupError = e;
        }
    }

    @Override
    public void start(Stage stage) {
        var view = new MainView(stage);
        stage.show();
        if (startupError != null) {
            view.showError(startupError.getMessage());
            stage.close();
            return;
        }
        new MainController(billing, view).initialize();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
