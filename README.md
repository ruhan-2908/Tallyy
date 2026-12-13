# Tallyy: Retail Store Operations and Point of Sale

Tallyy helps a retail business keep its product catalog, branch stock, customer details, and in-person sales in one workspace. Store owners and staff use it to prepare products for sale, check what is available at a location, complete a checkout, and review recorded orders.

## How Tallyy is organized

- **Store:** The business workspace. Store-level product categories, products, and customer records are shared across its branches.
- **Branch:** A store location. Inventory and sales orders are tracked for a specific branch.
- **Team member:** A user account assigned a role and, where applicable, a store or branch. The role and assignment determine which business data and actions the account can access.

Products belong to a store; quantities belong to a product at a particular branch. This lets a business keep one catalog while managing stock separately at each location.

## User types

| User type | Responsibilities and access |
| --- | --- |
| **Platform administrator** (`ROLE_ADMIN`) | Reviews store registrations, views registration details, approves/rejects requests, and blocks/unblocks stores. Does not access operational store or branch data. Can edit their own profile and password. |
| **Store owner** (`ROLE_STORE_ADMIN`) | Manages their store settings, all branches, catalog, stock, employees, customers, orders, refunds, and shift reports. Can create/remove store managers, branch managers, and cashiers; create/edit/delete branches; and delete the store after its branches, products, categories, and customers are removed. Any remaining staff accounts are deactivated and unassigned when the store is deleted. Can sell and refund at any branch. |
| **Store manager** (`ROLE_STORE_MANAGER`) | Manages daily operations across the store: branches (create/edit only), catalog, stock, branch managers and cashiers, customers, orders, refunds, and shift reports. Can sell and refund at any branch. Cannot change store settings, delete branches or stores, or manage store managers. |
| **Branch manager** (`ROLE_BRANCH_MANAGER`) | Manages stock, cashiers, customers, orders, refunds, and shift reports for their assigned branch. Can sell and refund only at that branch. Cannot edit the store catalog or manage branches. |
| **Branch cashier** (`ROLE_BRANCH_CASHIER`) | Sells and issues refunds for orders at their assigned branch without manager approval, manages customer records (except deletion), and starts/ends and views their own shift. Refunds count toward the cashier's shift totals. May discount up to 10% of the sale subtotal, whether entered as a percentage or an amount. Cannot change stock or manage staff. |

Customers are contact records attached to a store, not user accounts or login roles. All signed-in roles can edit their own profile and password; only the owner can edit store settings.

Permissions and store/branch status are enforced by the backend, not just by hiding controls in the interface. A pending, rejected or blocked store cannot use store operations; legacy stores with no stored status are treated as active.

## Typical store workflow

1. **Create a workspace.** The owner signs up and submits the store name, business type, description, and contact details. New stores start in pending status.
2. **Approve the store.** A platform administrator reviews and approves the request. Store operations remain unavailable until approval.
3. **Set up a location.** The owner creates the first branch with its address, contact information, working days, and opening and closing times.
4. **Prepare the catalog.** In **Products**, add categories and products with names, optional SKU and brand, selling price, MRP, description, and optional image URL.
5. **Set branch stock.** In **Inventory**, enter the on-hand quantity for each product at the selected branch. The dashboard flags products with five or fewer units as low stock.
6. **Serve a customer.** In **Point of sale**, search for products, add them to the basket, select a registered customer (or add one there), add a discount or note, and choose Cash, UPI, or Card as the payment type. Cashiers must start a shift before selling.
7. **Complete the sale.** Tallyy checks that the branch has enough stock and the customer belongs to the store, records the order, and reduces inventory by the quantities sold. Cashier discounts are capped at 10% of the subtotal.
8. **Handle returns.** Owners, store managers, branch managers, and cashiers can start refunds from **Orders** or order details; a cashier can refund only orders from their assigned branch, without manager approval. Refunds are attributed to the cashier who records them and count toward their shift totals. The **Refunds** screen is a record-only view.
9. **Review activity.** Use role-specific dashboards, **Reports**, **Shift reports**, **Orders**, **Refunds**, **Customers**, and shift summaries to review and manage activity.

## Main sections

| Section | What it is for |
| --- | --- |
| **Overview** | A selected-branch snapshot of recorded sales and orders, product and category counts, customer count, stock totals, recent orders, and low-stock items. |
| **Point of sale** | Search the catalog, build a basket, select a registered customer, select a payment type, and submit a checkout. A new customer can be added without losing the basket. |
| **Products** | Search and maintain the store catalog: add or edit product details, organize products by category, and delete products when appropriate. |
| **Inventory** | Review and update on-hand quantities for products at the active branch. Inventory is branch-specific; a change at one location does not automatically change another location's quantity. |
| **Orders** | Review sales recorded for the active branch, including order date, customer (or walk-in), payment type, and total. Start a new checkout from this section. |
| **Customers** | Add customers and search the store's customer list by name, email, or phone. Every new sale must be linked to a registered customer from the same store. |
| **Reports** | Review sales and refund totals for the selected period, filter by branch where permitted, and export order records as CSV. Reports do not start refunds. |
| **Shift reports** | Owners and store managers review all branch shifts; branch managers review shifts for their branch. Cashiers see only their own shift summary. Store-wide roles can filter by branch. |
| **Refunds** | Review recorded refunds. Start a refund from **Orders** or an order-details view; cashiers can refund orders from their assigned branch only. |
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
- **Branch switching:** The branch selector in the workspace header, including on mobile, when the account has more than one available branch.
- **Staff account creation and assignment:** **Employees**, with actions restricted according to role and branch.
- **Store approvals and moderation:** The platform administrator's **Stores** and **Pending requests** sections.

## Updated behavior and setup

- Owners and store managers can check out sales at any branch in their store. Cashiers and branch managers remain restricted to their assigned branch. Platform administrators can view store registration records but cannot access operational store data. Pending, rejected, or blocked stores cannot start shifts or create sales, while an open shift can still be ended.
- Only the store owner can delete a branch or store; branch deletion also remains blocked while active employees, orders, or inventory reference it. Store deletion is blocked while any branch, product, category, or customer remains. If the store is deleted, remaining staff accounts are retained but deactivated and unassigned. Store managers can create and edit branches but cannot delete them.
- Cashiers can issue refunds only for orders at their assigned branch; the refund is attributed to the cashier and included in their shift totals. Cashiers cannot delete customers. Their discount limit is 10% of the subtotal for both percentage and rupee discounts; the backend enforces this even if a request bypasses the checkout UI.
- Cashiers need an open shift to create sales or refunds. Owners and managers do not need shifts. A cashier may start multiple shifts in one day, but only one shift may be open at a time.
- Refunds start from **Orders** or order details. The **Refunds** and **Reports** sections display records and do not initiate refunds.
- Owners, store managers, and branch managers have a **Shift reports** screen showing cashier, start/end times, sales, refunds, and net sales. Store-wide roles can filter by branch; a cashier can read only their own shift reports.
- A cashier's current shift summary is calculated from its orders and refunds without writing a report during a read. Shift reports use their start/end time window, the date lookup accepts `YYYY-MM-DD`, and a day can have several shifts.
- Deleting a branch is blocked while active employees, orders, or inventory still reference it. Deactivated employees keep their store assignment when their branch is removed.
- Deleting a product that has appeared in an order hides it from the catalog and checkout but keeps order history intact. A product that has never been sold can be deleted along with its inventory records. Categories with products and customers with order history cannot be deleted.
- Product MRP and selling price are required, and selling price cannot exceed MRP. Refunds are rounded against the remaining order balance so the final partial refund cannot exceed the amount paid.
- Switching branches asks before clearing a non-empty sale. Held sales are stored per user and branch; resuming one preserves the current basket as a held sale and warns if the resumed quantities exceed available stock.
- A `401 Unauthorized` response to an authenticated request clears the expired session and returns the user to sign-in. Login uses the same error message for an unknown email and an incorrect password.
- User details are visible only to the user, a platform administrator, or an account authorized to manage that user's store or branch.
- Store administrators, store managers, branch managers, and cashiers can change their own password from **Settings → Change your password** using their current password. Existing password-reset permissions for managers are unchanged.
- Inactive employees can be reactivated from **Employees** by an authorized manager. An employee whose branch was removed must be assigned to a branch before reactivation; a branch cannot have two active branch managers.

### Running locally

The backend configuration reads `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, and `JWT_SECRET`; the committed template is [`backend/application.properties.example`](./backend/application.properties.example). Set these in the shell before starting the backend. Do not put database credentials or a JWT secret in source control.

For role testing, enable the development profile and set a local demo password (8–72 characters):

```powershell
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:DEMO_PASSWORD = "choose-a-local-demo-password"
```

The development seeder creates these accounts with that same password:

| Role | Sign-in email |
| --- | --- |
| Platform administrator | `platform-admin@example.test` |
| Store owner | `owner@example.test` |
| Store manager | `manager@example.test` |
| Branch manager | `branchmanager@example.test` |
| Cashier | `cashier@example.test` |

Sign out and sign in with another email to inspect its workspace. Demo seeding is for local development only; never use the demo profile or password in production.

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

In another terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open the Vite URL printed in the frontend terminal. The frontend defaults to `http://localhost:8080` for the backend; set `VITE_API_BASE_URL` before starting Vite if the backend uses another address.

### Existing MySQL database migration

Back up the database before applying schema changes. The following tables and columns use the default Hibernate physical naming for the entity and field names in this project. The old unidirectional shift-report collections create `shift_report_top_selling_products` and `shift_report_recent_orders`; confirm they exist before dropping them:

```sql
SHOW TABLES LIKE 'shift_report_top_selling_products';
SHOW TABLES LIKE 'shift_report_recent_orders';

DROP TABLE IF EXISTS shift_report_top_selling_products;
DROP TABLE IF EXISTS shift_report_recent_orders;
```

Widen the existing text columns so longer values accepted by the application are retained:

```sql
ALTER TABLE product MODIFY COLUMN image VARCHAR(2048) NULL;
ALTER TABLE product MODIFY COLUMN description VARCHAR(1000) NULL;
ALTER TABLE store MODIFY COLUMN description VARCHAR(1000) NULL;
ALTER TABLE refund MODIFY COLUMN reason VARCHAR(1000) NULL;
```

With the configured `spring.jpa.hibernate.ddl-auto=update`, Hibernate adds the new nullable `product.active` column to an existing schema. If schema changes are managed manually and automatic DDL is disabled, add it explicitly:

```sql
ALTER TABLE product ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
```

Do not run the manual `active` statement if Hibernate has already added that column.