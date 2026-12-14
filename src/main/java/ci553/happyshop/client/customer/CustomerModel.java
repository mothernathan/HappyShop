package ci553.happyshop.client.customer;

import ci553.happyshop.catalogue.Order;
import ci553.happyshop.catalogue.OrganisedTrolley;
import ci553.happyshop.catalogue.Product;
import ci553.happyshop.catalogue.Trolley;
import ci553.happyshop.storageAccess.DatabaseRW;
import ci553.happyshop.orderManagement.OrderHub;
import ci553.happyshop.utility.StorageLocation;
import ci553.happyshop.utility.ProductListFormatter;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

// This class includes TODO comments in addToTrolley() and checkout()
// indicating possible extension ideas to explore.
public class CustomerModel {
    public CustomerView cusView; //part of MVC
    private DatabaseRW databaseRW; //Interface type, not specific implementation
                                  //Benefits: Flexibility: Easily change the database implementation.
    public RemoveProductNotifier removeProduct; //product removal window

    private Product searchResult =null; // product found from search
    private Trolley trolley =  new OrganisedTrolley(); // holds the products currently in the customer's trolley

    // Data passed to CustomerView for UI updates (including search, trolley and receipt page)
    private String searchResultImageName = "imageHolder.jpg";
                    // Image file name representing the current search result.
                    // - Product image if a product is found
                   // - Default placeholder image otherwise
    private String searchResultProductText = "No product has been searched yet";
                  // Textual representation of the product from the search result.
                  // - Shows product details (e.g. "0001, 40-inch TV, ...") if found
                 // - Otherwise shows a status message
    private String trolleyContentsText = "";
                 // Textual representation of current trolley contents,
                 // used for display in the Trolley page
    private String receiptContentsText = "";
                 // Textual representation of the generated receipt after checkout,
                // used for display in the Receipt page

    // Dependency Injection via constructor
    public CustomerModel(DatabaseRW databaseRW){
        this.databaseRW = databaseRW;
    }

    //SELECT productID, description, image, unitPrice,inStock quantity
    void search() {
        // Read what the user typed in the unified search box
        String keyword = cusView.tfSearch.getText().trim();
        ArrayList<Product> results = new ArrayList<>();

        if (keyword.isEmpty()) {
            searchResultProductText = "Please type a product ID or keyword";
        }
        else {
            // The database decides ID vs keyword (it checks both and keeps any match)
            results = databaseRW.searchProducts(keyword);

            // Customers shouldn't see sold-out items
            results.removeIf(p -> p.getStockQuantity() <= 0);

            searchResultProductText = results.isEmpty()
                    ? "No products found for \"" + keyword + "\""
                    : results.size() + " products found. Select one to add.";
        }

        searchResult = null;                  // nothing is "chosen" until the user clicks a row
        cusView.updateSearchResults(results); // hand the list to the view
        updateView();                         // refresh the status text
    }

    void addToTrolley() {
        // Ask the ListView which row is highlighted right now
        Product selected = cusView.lvSearchResults.getSelectionModel().getSelectedItem();

        if (selected != null) {
            // Add a COPY with quantity 1. Your plusOne/minusOne change orderedQuantity
            // on the trolley's Product, so it must not be the same object as the one
            // in the search list.
            trolley.addProduct(new Product(
                    selected.getProductId(),
                    selected.getProductDescription(),
                    selected.getProductImageName(),
                    selected.getUnitPrice(),
                    0, // orderedQuantity
                    selected.getStockQuantity()));
            trolleyContentsText = ProductListFormatter.buildString(trolley.getProducts());
        }
        else {
            searchResultProductText = "Please select a product from the list first";
        }
        receiptContentsText = ""; // switch back to the trolley page if a receipt was showing
        updateView(); // this also calls cusView.updateTrolleyRows(...)
    }

    public void checkOut()  {
        if(!trolley.getProducts().isEmpty()){
            // Group the products in the trolley by productId to optimize stock checking
            // Check the database for sufficient stock for all products in the trolley.
            // If any products are insufficient, the update will be rolled back.
            // If all products are sufficient, the database will be updated, and insufficientProducts will be empty.
            // Note: If the trolley is already organized (merged and sorted), grouping is unnecessary.
            ArrayList<Product> groupedProducts= groupProductsById(trolley.getProducts());
            ArrayList<Product> insufficientProducts= databaseRW.purchaseStocks(groupedProducts);

            if(insufficientProducts.isEmpty()){ // If stock is sufficient for all products
                //get OrderHub and tell it to make a new Order
                OrderHub orderHub =OrderHub.getOrderHub();
                Order theOrder = orderHub.newOrder(trolley.getProducts());
                trolley.clear();
                trolleyContentsText ="";
                searchResult = null;
                searchResultProductText ="Thank you for shopping with us.";
                receiptContentsText = String.format(
                        "Order_ID: %s\nOrdered_Date_Time: %s\n%s",
                        theOrder.getOrderId(),
                        theOrder.getOrderedDateTime(),
                        ProductListFormatter.buildString(theOrder.getProductList())
                );
                System.out.println(receiptContentsText);
            }
            else{ // Some products have insufficient stock — build an error message to inform the customer
                StringBuilder errorMsg = new StringBuilder();
                for(Product p : insufficientProducts){
                    errorMsg.append("\u2022 "+ p.getProductId()).append(", ")
                            .append(p.getProductDescription()).append(" (Only ")
                            .append(p.getStockQuantity()).append(" available, ")
                            .append(p.getOrderedQuantity()).append(" requested)\n");
                }
                searchResult =null;

                //TODO
                // Add the following logic here:
                // 1. Remove products with insufficient stock from the trolley.
                // 2. Trigger a message window to notify the customer about the insufficient stock, rather than directly changing displayLaSearchResult.
                //You can use the provided RemoveProductNotifier class and its showRemovalMsg method for this purpose.
                //remember close the message window where appropriate (using method closeNotifierWindow() of RemoveProductNotifier class)
                searchResultProductText = "Checkout failed due to insufficient stock for the following products:\n" + errorMsg.toString();
                System.out.println("stock is not enough");
                if (removeProduct == null) {
                    removeProduct = new RemoveProductNotifier();
                    removeProduct.cusView = cusView;
                }
                removeProduct.showRemovalMsg(errorMsg.toString());
            }
        }
        else{
            trolleyContentsText = "Your trolley is empty";
            System.out.println("Your trolley is empty");
        }
        updateView();
    }

    /**
     * Groups products by their productId to optimize database queries and updates.
     * By grouping products, we can check the stock for a given `productId` once, rather than repeatedly
     */
    private ArrayList<Product> groupProductsById(ArrayList<Product> proList) {
        Map<String, Product> grouped = new HashMap<>();
        for (Product p : proList) {
            String id = p.getProductId();
            if (grouped.containsKey(id)) {
                Product existing = grouped.get(id);
                existing.setOrderedQuantity(existing.getOrderedQuantity() + p.getOrderedQuantity());
            }
            else {
                // Make a shallow copy to avoid modifying the original
                grouped.put(id,new Product(p.getProductId(),p.getProductDescription(),
                        p.getProductImageName(),p.getUnitPrice(),p.getOrderedQuantity(),p.getStockQuantity()));
            }
        }
        return new ArrayList<>(grouped.values());
    }

    void cancel(){
        trolley.clear();
        trolleyContentsText ="";
        updateView();
    }
    void closeReceipt(){
        receiptContentsText ="";
    }

    void updateView() {
        if(searchResult != null){
            searchResultImageName = searchResult.getProductImageName();
            String relativeImageUrl = StorageLocation.imageFolder + searchResultImageName; //relative file path, eg images/0001.jpg
            // Get the full absolute path to the image
            Path imageFullPath = Paths.get(relativeImageUrl).toAbsolutePath();
            searchResultImageName = imageFullPath.toUri().toString(); //get the image full Uri then convert to String
            System.out.println("Image absolute path: " + imageFullPath); // Debugging to ensure path is correct
        }
        else {
            searchResultImageName = "imageHolder.jpg";
        }
        cusView.update(searchResultImageName, searchResultProductText, trolleyContentsText, receiptContentsText);

        cusView.updateTrolleyRows(trolley.getProducts());
    }
     // extra notes:
     //Path.toUri(): Converts a Path object (a file or a directory path) to a URI object.
     //File.toURI(): Converts a File object (a file on the filesystem) to a URI object

    //for test
    public Trolley getTrolley() {
        return trolley;
    }

    public void plusOne(String productId) {
        for (Product p : trolley.getProducts()) {
            if (p.getProductId().equals(productId)) {
                p.addOrderedQuantity(1);
                break;
            }
        }
        refreshTrolley();
    }

    public void minusOne(String productId) {
        ArrayList<Product> list = trolley.getProducts();
        for (int i = 0; i < list.size(); i++) {
            Product p = list.get(i);
            //checks the product id that the button is being pressed
            //then either decrements it or remove from the list
            if (p.getProductId().equals(productId)) {
                if (p.getOrderedQuantity() > 1) {
                    p.addOrderedQuantity(-1);   // one fewer
                }
                else {
                    list.remove(i);             // last one, so remove the row
                }
                break;
            }
        }
        refreshTrolley();
    }

    private void refreshTrolley() {
        trolleyContentsText = trolley.getProducts().isEmpty()
                ? "" : ProductListFormatter.buildString(trolley.getProducts());
        updateView();
    }

}
