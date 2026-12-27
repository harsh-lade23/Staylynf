CREATE TABLE `beds` (
	`id` text PRIMARY KEY NOT NULL,
	`room_id` text NOT NULL,
	`bed_label` text NOT NULL,
	`custom_rent_override` real,
	`status` text DEFAULT 'VACANT' NOT NULL,
	`created_at` integer NOT NULL,
	FOREIGN KEY (`room_id`) REFERENCES `rooms`(`id`) ON UPDATE no action ON DELETE cascade
);
--> statement-breakpoint
CREATE INDEX `idx_beds_room` ON `beds` (`room_id`);--> statement-breakpoint
CREATE TABLE `complaints` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`tenancy_id` text NOT NULL,
	`category` text NOT NULL,
	`title` text NOT NULL,
	`description` text NOT NULL,
	`photo_r2_key` text,
	`status` text DEFAULT 'OPEN' NOT NULL,
	`assigned_to_user_id` text,
	`created_at` integer NOT NULL,
	`updated_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`tenancy_id`) REFERENCES `tenancies`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`assigned_to_user_id`) REFERENCES `users`(`id`) ON UPDATE no action ON DELETE set null
);
--> statement-breakpoint
CREATE INDEX `idx_complaints_property_status` ON `complaints` (`property_id`,`status`);--> statement-breakpoint
CREATE TABLE `floors` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`name` text NOT NULL,
	`wing_label` text,
	`sort_order` integer DEFAULT 0 NOT NULL,
	`is_archived` integer DEFAULT false NOT NULL,
	`created_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade
);
--> statement-breakpoint
CREATE INDEX `idx_floors_property` ON `floors` (`property_id`,`sort_order`);--> statement-breakpoint
CREATE TABLE `invoice_items` (
	`id` text PRIMARY KEY NOT NULL,
	`invoice_id` text NOT NULL,
	`item_type` text NOT NULL,
	`label` text NOT NULL,
	`amount` real NOT NULL,
	`metadata_json` text,
	FOREIGN KEY (`invoice_id`) REFERENCES `invoices`(`id`) ON UPDATE no action ON DELETE cascade
);
--> statement-breakpoint
CREATE INDEX `idx_invoice_items_invoice` ON `invoice_items` (`invoice_id`);--> statement-breakpoint
CREATE TABLE `invoices` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`tenancy_id` text NOT NULL,
	`billing_month` text NOT NULL,
	`total_amount` real NOT NULL,
	`paid_amount` real DEFAULT 0 NOT NULL,
	`status` text DEFAULT 'DUE' NOT NULL,
	`due_date` text NOT NULL,
	`created_at` integer NOT NULL,
	`updated_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`tenancy_id`) REFERENCES `tenancies`(`id`) ON UPDATE no action ON DELETE cascade
);
--> statement-breakpoint
CREATE UNIQUE INDEX `uq_invoices_tenancy_month` ON `invoices` (`tenancy_id`,`billing_month`);--> statement-breakpoint
CREATE INDEX `idx_invoices_property_month_status` ON `invoices` (`property_id`,`billing_month`,`status`);--> statement-breakpoint
CREATE TABLE `meter_readings` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`room_id` text NOT NULL,
	`billing_month` text NOT NULL,
	`previous_reading` real NOT NULL,
	`current_reading` real NOT NULL,
	`rate_per_unit` real NOT NULL,
	`photo_r2_key` text,
	`recorded_by_user_id` text NOT NULL,
	`recorded_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`room_id`) REFERENCES `rooms`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`recorded_by_user_id`) REFERENCES `users`(`id`) ON UPDATE no action ON DELETE no action
);
--> statement-breakpoint
CREATE UNIQUE INDEX `uq_meter_room_month` ON `meter_readings` (`room_id`,`billing_month`);--> statement-breakpoint
CREATE INDEX `idx_meter_property_month` ON `meter_readings` (`property_id`,`billing_month`);--> statement-breakpoint
CREATE TABLE `notices` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`floor_id` text,
	`title` text NOT NULL,
	`body` text NOT NULL,
	`created_by_user_id` text NOT NULL,
	`created_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`floor_id`) REFERENCES `floors`(`id`) ON UPDATE no action ON DELETE set null,
	FOREIGN KEY (`created_by_user_id`) REFERENCES `users`(`id`) ON UPDATE no action ON DELETE no action
);
--> statement-breakpoint
CREATE INDEX `idx_notices_property_created` ON `notices` (`property_id`,`created_at`);--> statement-breakpoint
CREATE TABLE `payments` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`invoice_id` text NOT NULL,
	`client_mutation_id` text NOT NULL,
	`amount` real NOT NULL,
	`mode` text NOT NULL,
	`upi_ref` text,
	`proof_r2_key` text,
	`verification_status` text DEFAULT 'APPROVED' NOT NULL,
	`recorded_by_user_id` text NOT NULL,
	`note` text,
	`paid_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`invoice_id`) REFERENCES `invoices`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`recorded_by_user_id`) REFERENCES `users`(`id`) ON UPDATE no action ON DELETE no action
);
--> statement-breakpoint
CREATE UNIQUE INDEX `payments_client_mutation_id_unique` ON `payments` (`client_mutation_id`);--> statement-breakpoint
CREATE INDEX `idx_payments_invoice` ON `payments` (`invoice_id`);--> statement-breakpoint
CREATE INDEX `idx_payments_property_verification` ON `payments` (`property_id`,`verification_status`);--> statement-breakpoint
CREATE TABLE `properties` (
	`id` text PRIMARY KEY NOT NULL,
	`owner_id` text NOT NULL,
	`name` text NOT NULL,
	`address` text NOT NULL,
	`city` text NOT NULL,
	`upi_id` text,
	`electricity_rate_per_unit` real DEFAULT 9 NOT NULL,
	`billing_day` integer DEFAULT 1 NOT NULL,
	`billing_cycle_type` text DEFAULT 'CALENDAR_MONTH' NOT NULL,
	`wifi_name` text,
	`wifi_password` text,
	`house_rules` text,
	`created_at` integer NOT NULL,
	`updated_at` integer NOT NULL,
	FOREIGN KEY (`owner_id`) REFERENCES `users`(`id`) ON UPDATE no action ON DELETE cascade
);
--> statement-breakpoint
CREATE INDEX `idx_properties_owner` ON `properties` (`owner_id`);--> statement-breakpoint
CREATE TABLE `property_staff` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`user_id` text NOT NULL,
	`role` text DEFAULT 'WARDEN' NOT NULL,
	`permissions_json` text NOT NULL,
	`is_active` integer DEFAULT true NOT NULL,
	`created_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`user_id`) REFERENCES `users`(`id`) ON UPDATE no action ON DELETE cascade
);
--> statement-breakpoint
CREATE UNIQUE INDEX `uq_property_staff_pair` ON `property_staff` (`property_id`,`user_id`);--> statement-breakpoint
CREATE INDEX `idx_property_staff_user` ON `property_staff` (`user_id`);--> statement-breakpoint
CREATE TABLE `room_types` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`name` text NOT NULL,
	`default_bed_capacity` integer DEFAULT 2 NOT NULL,
	`default_monthly_rent` real NOT NULL,
	`amenities_json` text DEFAULT '[]' NOT NULL,
	`is_default` integer DEFAULT false NOT NULL,
	`created_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade
);
--> statement-breakpoint
CREATE INDEX `idx_room_types_property` ON `room_types` (`property_id`);--> statement-breakpoint
CREATE TABLE `rooms` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`floor_id` text NOT NULL,
	`room_type_id` text,
	`room_number` text NOT NULL,
	`electricity_mode` text DEFAULT 'SUB_METER' NOT NULL,
	`has_sub_meter` integer DEFAULT true NOT NULL,
	`custom_rent_override` real,
	`amenities_override_json` text,
	`created_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`floor_id`) REFERENCES `floors`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`room_type_id`) REFERENCES `room_types`(`id`) ON UPDATE no action ON DELETE set null
);
--> statement-breakpoint
CREATE UNIQUE INDEX `uq_rooms_property_number` ON `rooms` (`property_id`,`room_number`);--> statement-breakpoint
CREATE INDEX `idx_rooms_floor` ON `rooms` (`floor_id`);--> statement-breakpoint
CREATE TABLE `tenancies` (
	`id` text PRIMARY KEY NOT NULL,
	`property_id` text NOT NULL,
	`bed_id` text NOT NULL,
	`tenant_user_id` text,
	`tenant_name` text NOT NULL,
	`tenant_phone` text NOT NULL,
	`invite_code` text NOT NULL,
	`move_in_date` text NOT NULL,
	`notice_date` text,
	`move_out_date` text,
	`agreed_rent` real NOT NULL,
	`security_deposit` real DEFAULT 0 NOT NULL,
	`notice_period_days` integer DEFAULT 30 NOT NULL,
	`kyc_r2_key` text,
	`status` text DEFAULT 'ACTIVE' NOT NULL,
	`created_at` integer NOT NULL,
	`updated_at` integer NOT NULL,
	FOREIGN KEY (`property_id`) REFERENCES `properties`(`id`) ON UPDATE no action ON DELETE cascade,
	FOREIGN KEY (`bed_id`) REFERENCES `beds`(`id`) ON UPDATE no action ON DELETE restrict,
	FOREIGN KEY (`tenant_user_id`) REFERENCES `users`(`id`) ON UPDATE no action ON DELETE set null
);
--> statement-breakpoint
CREATE UNIQUE INDEX `tenancies_invite_code_unique` ON `tenancies` (`invite_code`);--> statement-breakpoint
CREATE INDEX `idx_tenancies_property_status` ON `tenancies` (`property_id`,`status`);--> statement-breakpoint
CREATE INDEX `idx_tenancies_tenant_user` ON `tenancies` (`tenant_user_id`);--> statement-breakpoint
CREATE INDEX `idx_tenancies_bed` ON `tenancies` (`bed_id`);--> statement-breakpoint
CREATE TABLE `users` (
	`id` text PRIMARY KEY NOT NULL,
	`firebase_uid` text NOT NULL,
	`name` text NOT NULL,
	`phone` text,
	`email` text,
	`default_role` text DEFAULT 'TENANT' NOT NULL,
	`fcm_token` text,
	`created_at` integer NOT NULL,
	`updated_at` integer NOT NULL
);
--> statement-breakpoint
CREATE UNIQUE INDEX `users_firebase_uid_unique` ON `users` (`firebase_uid`);--> statement-breakpoint
CREATE INDEX `idx_users_phone` ON `users` (`phone`);