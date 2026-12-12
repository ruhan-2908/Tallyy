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

## Additional backend workflows

Store registrations require platform approval. The dev-only demo seeder creates an active demo store so local role workflows can be tested without approval setup.

## Sign in and test each role

### A customer is not an app login

Tallyy does not currently have customer sign-in. A **customer** is a contact record that staff can add under **Customers** and optionally attach to a checkout. The sign-up screen creates a **store administrator** account (`ROLE_STORE_ADMIN`), not a customer account. Store staff sign in with their own employee email and password.

### Seed local demo accounts

The backend seeds five repeat-safe demo accounts only when the `dev` profile is enabled. Set `DEMO_PASSWORD` before starting the backend with that profile:

```powershell
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:DEMO_PASSWORD = "choose-a-local-demo-password"
```

The seeder creates `platform-admin@example.test` (`ROLE_ADMIN`), `owner@example.test` (`ROLE_STORE_ADMIN`) with an active demo store and one branch, `manager@example.test` (`ROLE_STORE_MANAGER`), `branchmanager@example.test` (`ROLE_BRANCH_MANAGER`), and `cashier@example.test` (`ROLE_BRANCH_CASHIER`). All five use the `DEMO_PASSWORD` value. It never replaces an existing password or account; mismatched role/store/branch assignments are reported in the backend log. Sign in as any of these accounts with the same password. Keep these credentials and the dev profile local only.

To try the approval flow instead, start without the dev profile, sign up a new owner, then sign in as the platform admin and use **Pending requests** to approve the store. The owner can then sign in again and create the first branch.

### What to check after signing in

| Sign in as | What you should see or be able to do |
| --- | --- |
| **Platform administrator** | Platform metrics, registrations, store-status chart, store search/details, approval/rejection/blocking, CSV export, profile and password settings. |
| **Store administrator / owner** | Store-wide dashboard and reports, branch/catalog/inventory/team/customer operations; only the owner can edit store details and manage store managers. |
| **Store manager** | Store-wide dashboard and reports, branches/catalog/inventory/team/customer operations; cannot edit store details or create/remove store managers. |
| **Branch manager** | Assigned-branch sales, payment and product performance, refunds, inventory, customer records and cashier management; cannot edit the store catalog. |
| **Branch cashier** | POS, held sales, receipts, order history, eligible refunds, customer records, and shift start/closeout summary; stock and employee changes are denied. |

### See the dashboard change

1. Sign in as the store administrator and note the active branch's stock and order totals.
2. Sign out, then sign in as `cashier@example.test`.
3. In **Point of sale**, sell a product that has stock. The checkout records an order and reduces the branch's stock.
4. Open **Overview**, **Inventory**, or **Orders** to see the updated stock and order data. Products with five or fewer units are flagged as low stock.
5. Sign back in as the store administrator or store manager to review the same branch's updated activity. A user assigned to a different branch will see that branch's data instead.

Use separate browser profiles if you want to keep several role sessions open at once. Otherwise, sign out before switching users; each browser profile stores one current Tallyy session.

When changing a store's status, its owner and employees are restricted from store operations until it is active again. Existing database rows with a null status remain operational and are presented as active; no existing data is dropped.

## Current scope and limitations

- Cash, UPI, and Card are recorded as the order's payment type. The current checkout does not itself connect to a payment provider or charge a payment method.
- The current interface does not include tax or online-ordering workflows.
- What each person can view or change depends on their assigned role, store, and branch.

## Run Tallyy locally

### Prerequisites

- Java 21 or newer
- Node.js compatible with Vite 8 and npm
- MySQL running locally

Create the database once:

```powershell
mysql -u root -p -e "CREATE DATABASE tallyy;"
```

### Start the backend

In a PowerShell terminal:

```powershell
cd .\backend
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3306/tallyy"
$env:SPRING_DATASOURCE_USERNAME = "root"
$env:SPRING_DATASOURCE_PASSWORD = "your_mysql_password"
$env:JWT_SECRET = "replace-with-a-private-random-secret-at-least-32-characters-long"
# Optional: uncomment to enable local demo accounts.
# $env:SPRING_PROFILES_ACTIVE = "dev"
# $env:DEMO_PASSWORD = "choose-a-local-demo-password"
.\mvnw.cmd spring-boot:run
```

Use your MySQL username and password. Keep the JWT secret private; it must contain at least 32 bytes. Omit the two optional demo variables when you do not want local demo accounts. The API listens on `http://localhost:8080`.

### Start the frontend

Open a second PowerShell terminal:

```powershell
cd .\frontend
npm ci
npm run dev
```

Open the localhost URL printed by Vite (normally `http://localhost:5173`). The frontend uses `http://localhost:8080` as its API by default. To use another API URL, set `VITE_API_BASE_URL` before starting Vite.

### Run checks

Backend tests use an in-memory H2 database and do not require MySQL:

```powershell
cd .\backend
.\mvnw.cmd test
```

Frontend checks:

```powershell
cd .\frontend
npm run lint
npm run build
```
