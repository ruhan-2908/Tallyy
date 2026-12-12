# Tallyy: Retail Store Operations and Point of Sale

Tallyy helps a retail business keep its product catalog, branch stock, customer details, and in-person sales in one workspace. Store owners and staff use it to prepare products for sale, check what is available at a location, complete a checkout, and review recorded orders.

## How Tallyy is organized

- **Store:** The business workspace. Store-level product categories, products, and customer records are shared across its branches.
- **Branch:** A store location. Inventory and sales orders are tracked for a specific branch.
- **Team member:** A user account assigned a role and, where applicable, a store or branch. The role and assignment determine which business data and actions the account can access.

Products belong to a store; quantities belong to a product at a particular branch. This lets a business keep one catalog while managing stock separately at each location.

## User types

| User type | Typical responsibilities | Access in the current app |
| --- | --- | --- |
| **Store administrator / owner** (`ROLE_STORE_ADMIN`) | Owns the business workspace and oversees its branches and operations. | Store-wide access. Can edit store details and create or remove store managers. New stores wait for platform approval before operations are enabled. |
| **Store manager** (`ROLE_STORE_MANAGER`) | Runs day-to-day operations across the store. | Store-wide operations and all branches, but cannot edit store details or manage other store managers. |
| **Branch manager** (`ROLE_BRANCH_MANAGER`) | Oversees the assigned location, its stock, and its sales activity. | Assigned-branch reports, refunds, inventory and cashier management; cannot change the store-wide catalog. |
| **Branch cashier** (`ROLE_BRANCH_CASHIER`) | Rings up purchases and serves customers at the counter. | Assigned-branch point of sale, order history, customers and shift summary. Cannot change stock, products or employees. |
| **Platform administrator** (`ROLE_ADMIN`) | Reviews new stores and oversees platform-wide store status. | Dedicated platform dashboard with store metrics, search, details, approval/rejection, blocking/unblocking, CSV export and account settings. |

Permissions and store/branch status are enforced by the backend, not just by hiding controls in the interface. A pending, rejected or blocked store cannot use store operations; legacy stores with no stored status are treated as active.

## Typical store workflow

1. **Create a workspace.** The owner signs up and submits the store name, business type, description, and contact details. New stores start in pending status.
2. **Approve the store.** A platform administrator reviews and approves the request. Store operations remain unavailable until approval.
3. **Set up a location.** The owner creates the first branch with its address, contact information, working days, and opening and closing times.
4. **Prepare the catalog.** In **Products**, add categories and products with names, optional SKU and brand, selling price, MRP, description, and optional image URL.
5. **Set branch stock.** In **Inventory**, enter the on-hand quantity for each product at the selected branch. The dashboard flags products with five or fewer units as low stock.
6. **Serve a customer.** In **Point of sale**, search for products, add them to the basket, adjust quantities, optionally select a saved customer, add a discount or note, and choose Cash, UPI, or Card as the payment type.
7. **Complete the sale.** Tallyy checks that the branch has enough stock, records the order, and reduces inventory by the quantities sold.
8. **Review activity.** Use role-specific dashboards, reports, **Orders**, **Refunds**, **Customers**, and shift summaries to review and manage activity.

## Main sections

| Section | What it is for |
| --- | --- |
| **Overview** | A selected-branch snapshot of recorded sales and orders, product and category counts, customer count, stock totals, recent orders, and low-stock items. |
| **Point of sale** | Search the catalog, build a basket, choose a saved customer or a walk-in sale, select a payment type, and submit a checkout. |
| **Products** | Search and maintain the store catalog: add or edit product details, organize products by category, and delete products when appropriate. |
| **Inventory** | Review and update on-hand quantities for products at the active branch. Inventory is branch-specific; a change at one location does not automatically change another location's quantity. |
| **Orders** | Review sales recorded for the active branch, including order date, customer (or walk-in), payment type, and total. Start a new checkout from this section. |
| **Customers** | Add customers and search the store's customer list by name, email, or phone. Customer details can be attached to a sale at checkout but are optional. |
| **Reports and refunds** | Review sales and refunds with branch/date filters where permitted; store reports can be exported as CSV. Branch managers can record eligible refunds. |
| **Employees** | Create and manage permitted team roles. Branch managers can manage cashiers in their branch; store managers can manage branch managers and cashiers; only the owner can manage store managers. |
| **Platform administration** | Review registrations and store statuses, search stores, view store details, approve/reject/block/unblock stores, export the directory as CSV, and update the admin profile/password. |
| **Workspace and branch selection** | Complete the initial store and first-branch setup. When multiple branches are available to the account, select the location whose inventory and sales should be shown. |

## Where each feature is performed

- **Store details and the first branch:** The guided setup shown after the store administrator signs in; first-time store requests must be approved before branch operations can be completed.
- **Product and category maintenance:** **Products**.
- **Branch stock counts and restocking:** **Inventory**, or the quick action on **Overview**.
- **A customer purchase:** **Point of sale**, or **New sale** from **Overview** or **Orders**.
- **Sales history:** **Orders**, with recent activity also shown on **Overview**.
- **Customer records:** **Customers**; saved customers can also be selected during checkout.
- **Branch switching:** The branch selector in the workspace navigation/header, when the account has more than one available branch.
- **Staff account creation and assignment:** **Employees**, with actions restricted according to role and branch.
- **Store approvals and moderation:** The platform administrator's **Stores** and **Pending requests** sections.