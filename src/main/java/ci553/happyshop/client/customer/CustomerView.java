package ci553.happyshop.client.customer;

import ci553.happyshop.utility.UIStyle;
import ci553.happyshop.utility.WinPosManager;
import ci553.happyshop.utility.WindowBounds;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.stage.Stage;
import ci553.happyshop.catalogue.Product;
import java.util.ArrayList;

import ci553.happyshop.catalogue.Product;
import ci553.happyshop.utility.StorageLocation;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
/**
 * The CustomerView is separated into two sections by a line :
 *
 * 1. Search Page – Always visible, allowing customers to browse and search for products.
 * 2. the second page – display either the Trolley Page or the Receipt Page
 *    depending on the current context. Only one of these is shown at a time.
 */

public class CustomerView  {
    public CustomerController cusController;

    private final int WIDTH = UIStyle.customerWinWidth;
    private final int HEIGHT = UIStyle.customerWinHeight;
    private final int COLUMN_WIDTH = WIDTH / 2 - 10;

    private HBox hbRoot; // Top-level layout manager
    private VBox vbTrolleyPage;  //vbTrolleyPage and vbReceiptPage will swap with each other when need
    private VBox vbReceiptPage;

    TextField tfId; //for user input on the search page. Made accessible so it can be accessed or modified by CustomerModel
    TextField tfKeyword; // part of the product description
                         // for user input on the search page.
                         // Optional extension: made accessible so it can be accessed by CustomerModel

    TextField tfSearch; // replacement for tfID and tfKeyword
    private ObservableList<Product> searchResultsCopy; //Allows the list to be updated by watching ListView
    ListView<Product> lvSearchResults; //The list that the customer and scroll for results


    //four UI controls needs updating when program going on
    private ImageView ivProduct; //image area in searchPage
    private Label lbProductText;//product text info in searchPage
    private VBox vbTrolleyRows; // one HBox per product, rebuilt on every update
    private Label lbTotal; // total price shown under the trolley rows
    private TextArea taReceipt;//in receipt page

    // Holds a reference to this CustomerView window for future access and management
    // (e.g., positioning the removeProductNotifier when needed).
    private Stage viewWindow;

    public void start(Stage window) {
        VBox vbSearchPage = createSearchPage();
        vbTrolleyPage = CreateTrolleyPage();
        vbReceiptPage = createReceiptPage();

        // Create a divider line
        Line line = new Line(0, 0, 0, HEIGHT);
        line.setStrokeWidth(4);
        line.setStroke(Color.PINK);
        VBox lineContainer = new VBox(line);
        lineContainer.setPrefWidth(4); // Give it some space
        lineContainer.setAlignment(Pos.CENTER);

        hbRoot = new HBox(10, vbSearchPage, lineContainer, vbTrolleyPage); //initialize to show trolleyPage
        hbRoot.setAlignment(Pos.CENTER);
        hbRoot.setStyle(UIStyle.rootStyleGreen);

        Scene scene = new Scene(hbRoot, WIDTH, HEIGHT);
        window.setScene(scene);
        window.setTitle("🛒 HappyShop Standard Customer Client");
        WinPosManager.registerWindow(window,WIDTH,HEIGHT); //calculate position x and y for this window
        window.show();
        viewWindow=window;// Sets viewWindow to this window for future reference and management.
    }

    private VBox createSearchPage() {
        Label laPageTitle = new Label("🔍 Browse & Search Products 🔍");
        laPageTitle.setStyle(UIStyle.labelTitleStyle);

        // --- ONE search box (replaces the ID box and the keyword box) ---
        Label laSearch = new Label("Search:");
        laSearch.setStyle(UIStyle.labelStyle);
        tfSearch = new TextField();
        tfSearch.setPromptText("Product ID or keyword");
        tfSearch.setStyle(UIStyle.customerTextFieldStyle);
        // Pressing Enter does the same as clicking the Search button
        tfSearch.setOnAction(e -> cusController.doAction("Search"));
        HBox hbSearch = new HBox(10, laSearch, tfSearch);

        Label laPlaceHolder = new Label(" ".repeat(15));
        Button btnSearch = new Button("Search");
        btnSearch.setStyle(UIStyle.buttonStyle);
        btnSearch.setOnAction(this::buttonClicked);
        Button btnAddToTrolley = new Button("Add to Trolley");
        btnAddToTrolley.setStyle(UIStyle.buttonStyle);
        btnAddToTrolley.setOnAction(this::buttonClicked);
        HBox hbBtns = new HBox(10, laPlaceHolder, btnSearch, btnAddToTrolley);

        // --- The scrolling results list ---
        // 1. The "tray": an observable list. Change it and the ListView redraws itself.
        searchResultsCopy = FXCollections.observableArrayList();
        // 2. The ListView watches the tray. It has a scrollbar built in.
        lvSearchResults = new ListView<>(searchResultsCopy);
        lvSearchResults.setPrefHeight(180);
        lvSearchResults.setFixedCellSize(50);
        // 3. The cell factory only controls how EACH ROW LOOKS (image + text)
        lvSearchResults.setCellFactory(param -> new ListCell<Product>() {
            @Override
            protected void updateItem(Product product, boolean empty) {
                super.updateItem(product, empty);   // always call super first
                if (empty || product == null) {
                    setGraphic(null);               // blank row
                } else {
                    Path imagePath = Paths.get(StorageLocation.imageFolder
                            + product.getProductImageName()).toAbsolutePath();
                    ImageView iv;
                    try {
                        iv = new ImageView(new Image(imagePath.toUri().toString(), 50, 45, true, true));
                    } catch (Exception e) {
                        iv = new ImageView(new Image("imageHolder.jpg", 50, 45, true, true));
                    }
                    Label text = new Label(String.format("%s  %s  £%.2f",
                            product.getProductId(),
                            product.getProductDescription(),
                            product.getUnitPrice()));
                    setGraphic(new HBox(10, iv, text));
                }
            }
        });

        // Status text (e.g. "3 products found") stays in this row. The image beside it is now just the placeholder
        ivProduct = new ImageView("imageHolder.jpg");
        ivProduct.setFitHeight(60);
        ivProduct.setFitWidth(60);
        ivProduct.setPreserveRatio(true);
        ivProduct.setSmooth(true);

        lbProductText = new Label("Thank you for shopping with us.");
        lbProductText.setWrapText(true);
        lbProductText.setMinHeight(Label.USE_PREF_SIZE);
        lbProductText.setStyle(UIStyle.labelMulLineStyle);
        HBox hbSearchResult = new HBox(5, ivProduct, lbProductText);
        hbSearchResult.setAlignment(Pos.CENTER_LEFT);

        VBox vbSearchPage = new VBox(15, laPageTitle, hbSearch, hbBtns, lvSearchResults, hbSearchResult);
        vbSearchPage.setPrefWidth(COLUMN_WIDTH);
        vbSearchPage.setAlignment(Pos.TOP_CENTER);
        vbSearchPage.setStyle("-fx-padding: 15px;");

        return vbSearchPage;
    }

    private VBox CreateTrolleyPage() {
        Label laPageTitle = new Label("🛒🛒  Trolley 🛒🛒");
        laPageTitle.setStyle(UIStyle.labelTitleStyle);

        //changed from a textfield to vbox to accommodate for buttons
        //for each product row in the trolley
        vbTrolleyRows = new VBox(5);
        ScrollPane spTrolley = new ScrollPane(vbTrolleyRows);
        spTrolley.setFitToWidth(true);
        spTrolley.setPrefSize(WIDTH/2, HEIGHT-50);
        //total amount label must be made separately
        lbTotal = new Label("Total: £0.00");
        lbTotal.setStyle(UIStyle.labelStyle);

        Button btnCancel = new Button("Cancel");
        btnCancel.setOnAction(this::buttonClicked);
        btnCancel.setStyle(UIStyle.buttonStyle);

        Button btnCheckout = new Button("Check Out");
        btnCheckout.setOnAction(this::buttonClicked);
        btnCheckout.setStyle(UIStyle.buttonStyle);

        HBox hbBtns = new HBox(10, btnCancel,btnCheckout);
        hbBtns.setStyle("-fx-padding: 15px;");
        hbBtns.setAlignment(Pos.CENTER);

        vbTrolleyPage = new VBox(15, laPageTitle, spTrolley, lbTotal, hbBtns);
        vbTrolleyPage.setPrefWidth(COLUMN_WIDTH);
        vbTrolleyPage.setAlignment(Pos.TOP_CENTER);
        vbTrolleyPage.setStyle("-fx-padding: 15px;");
        return vbTrolleyPage;
    }

    private VBox createReceiptPage() {
        Label laPageTitle = new Label("Receipt");
        laPageTitle.setStyle(UIStyle.labelTitleStyle);

        taReceipt = new TextArea();
        taReceipt.setEditable(false);
        taReceipt.setPrefSize(WIDTH/2, HEIGHT-50);

        Button btnCloseReceipt = new Button("OK & Close"); //btn for closing receipt and showing trolley page
        btnCloseReceipt.setStyle(UIStyle.buttonStyle);

        btnCloseReceipt.setOnAction(this::buttonClicked);

        vbReceiptPage = new VBox(15, laPageTitle, taReceipt, btnCloseReceipt);
        vbReceiptPage.setPrefWidth(COLUMN_WIDTH);
        vbReceiptPage.setAlignment(Pos.TOP_CENTER);
        vbReceiptPage.setStyle(UIStyle.rootStyleYellow);
        return vbReceiptPage;
    }


    private void buttonClicked(ActionEvent event) {
        Button btn = (Button)event.getSource();
        String action = btn.getText();
        if(action.equals("Add to Trolley")){
            showTrolleyOrReceiptPage(vbTrolleyPage); //ensure trolleyPage shows if the last customer did not close their receiptPage
        }
        if(action.equals("OK & Close")){
            showTrolleyOrReceiptPage(vbTrolleyPage);
        }
        cusController.doAction(action);
    }


    public void update(String productImageName, String productTextInfo, String trolley, String receipt) {
        System.out.println("VIEW UPDATE REACHED");
        ivProduct.setImage(new Image(productImageName));
        lbProductText.setText(productTextInfo);

        if (!receipt.equals("")) {
            showTrolleyOrReceiptPage(vbReceiptPage);
            taReceipt.setText(receipt);
        }
    }

    // Replaces the last child of hbRoot with the specified page.
    // the last child is either vbTrolleyPage or vbReceiptPage.
    private void showTrolleyOrReceiptPage(Node pageToShow) {
        int lastIndex = hbRoot.getChildren().size() - 1;
        if (lastIndex >= 0) {
            hbRoot.getChildren().set(lastIndex, pageToShow);
        }
    }

    WindowBounds getWindowBounds() {
        return new WindowBounds(viewWindow.getX(), viewWindow.getY(),
                  viewWindow.getWidth(), viewWindow.getHeight());
    }

    void updateTrolleyRows(ArrayList<Product> products) {
        vbTrolleyRows.getChildren().clear();
        double total = 0;

        for (Product p : products) {
            String id = p.getProductId();
            double lineTotal = p.getUnitPrice() * p.getOrderedQuantity();
            total += lineTotal;

            Label lbl = new Label(String.format("%s  %s  x%d", id, p.getProductDescription(), p.getOrderedQuantity()));
            lbl.setPrefWidth(COLUMN_WIDTH - 110);
            lbl.setWrapText(true);

            Button minus = new Button("-");
            minus.setOnAction(e -> cusController.minusOne(id));
            Button plus = new Button("+");
            plus.setOnAction(e -> cusController.plusOne(id));

            vbTrolleyRows.getChildren().add(new HBox(8, lbl, minus, plus));
        }
        lbTotal.setText(String.format("Total: £%.2f", total));
    }

    // Called by the model after a search.
    // setAll = clear the tray and add the new products in one step.
    // The ListView notices and redraws itself.
    void updateSearchResults(ArrayList<Product> results) {
        searchResultsCopy.setAll(results);
    }
}
