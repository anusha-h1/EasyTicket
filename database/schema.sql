create table if not exists roles (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  name varchar(190) not null unique
) engine=InnoDB default charset=utf8mb4;
create table if not exists users (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  role bigint not null,
  email varchar(190) not null unique,
  password varchar(190) not null,
  name varchar(190) not null,
  city varchar(190) not null,
  interests varchar(190) not null,
  blocked boolean not null default 0,
  version int not null default 0,
  foreign key (role) references roles(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists organizers (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  owner bigint not null unique,
  company varchar(190) not null,
  foreign key (owner) references users(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists categories (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  name varchar(190) not null unique
) engine=InnoDB default charset=utf8mb4;
create table if not exists venues (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  owner bigint not null,
  name varchar(190) not null,
  address varchar(190) not null,
  city varchar(190) not null,
  state varchar(190) not null,
  capacity int not null,
  description text not null,
  unique(city,name),
  foreign key (owner) references users(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists seats (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  venue bigint not null,
  label varchar(190) not null,
  tier varchar(190) not null,
  disabled boolean not null default 0,
  unique(venue,label),
  foreign key (venue) references venues(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists events (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  owner bigint not null,
  category bigint not null,
  title varchar(190) not null,
  description text not null,
  poster mediumtext not null,
  banner mediumtext not null,
  city varchar(190) not null,
  language varchar(190) not null,
  age varchar(190) not null,
  duration int not null,
  status varchar(190) not null,
  updated timestamp not null default current_timestamp on update current_timestamp,
  index(status,city,category),
  foreign key (owner) references users(id),
  foreign key (category) references categories(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists shows (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  event_id bigint not null,
  venue bigint not null,
  starts datetime not null,
  ends datetime not null,
  opens datetime not null,
  closes datetime not null,
  status varchar(190) not null,
  index(venue,starts),
  index(event_id,starts),
  check(opens<closes and closes<=starts and starts<ends),
  foreign key (event_id) references events(id),
  foreign key (venue) references venues(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists bookings (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  customer bigint not null,
  show_id bigint not null,
  status varchar(190) not null,
  expires datetime not null,
  subtotal decimal(12,2) not null,
  fee decimal(12,2) not null,
  discount decimal(12,2) not null default 0,
  total decimal(12,2) not null,
  reason varchar(190) null,
  reminded boolean not null default 0,
  index(customer,created),
  index(status,expires),
  foreign key (customer) references users(id),
  foreign key (show_id) references shows(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists show_seats (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  show_id bigint not null,
  seat bigint not null,
  price decimal(12,2) not null,
  status varchar(190) not null,
  booking bigint null,
  unique(show_id,seat),
  index(show_id,status),
  check(price>0),
  foreign key (show_id) references shows(id),
  foreign key (seat) references seats(id),
  foreign key (booking) references bookings(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists booking_seats (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  booking bigint not null,
  inventory bigint not null,
  price decimal(12,2) not null,
  unique(booking,inventory),
  foreign key (booking) references bookings(id),
  foreign key (inventory) references show_seats(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists payments (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  booking bigint not null unique,
  txn varchar(190) not null unique,
  method varchar(190) not null,
  amount decimal(12,2) not null,
  status varchar(190) not null,
  foreign key (booking) references bookings(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists tickets (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  item bigint not null unique,
  token varchar(190) not null unique,
  status varchar(190) not null,
  foreign key (item) references booking_seats(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists refunds (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  payment bigint not null unique,
  amount decimal(12,2) not null,
  status varchar(190) not null,
  foreign key (payment) references payments(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists reviews (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  customer bigint not null,
  event_id bigint not null,
  rating int not null,
  comment text not null,
  unique(customer,event_id),
  check(rating between 1 and 5),
  foreign key (customer) references users(id),
  foreign key (event_id) references events(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists wishlist (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  customer bigint not null,
  event_id bigint not null,
  unique(customer,event_id),
  foreign key (customer) references users(id),
  foreign key (event_id) references events(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists notifications (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  recipient bigint not null,
  message varchar(190) not null,
  seen boolean not null default 0,
  index(recipient,seen),
  foreign key (recipient) references users(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists coupons (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  code varchar(190) not null unique,
  kind varchar(190) not null,
  amount decimal(12,2) not null,
  minimum decimal(12,2) not null,
  cap decimal(12,2) not null,
  expires datetime not null,
  quota int not null,
  active boolean not null default 1,
  first_only boolean not null,
  event_id bigint null,
  foreign key (event_id) references events(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists coupon_usage (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  coupon bigint not null,
  booking bigint not null unique,
  foreign key (coupon) references coupons(id),
  foreign key (booking) references bookings(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists waiting_list (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  customer bigint not null,
  show_id bigint not null,
  quantity int not null,
  status varchar(190) not null,
  unique(customer,show_id),
  foreign key (customer) references users(id),
  foreign key (show_id) references shows(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists recently_viewed (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  customer bigint not null,
  event_id bigint not null,
  unique(customer,event_id),
  foreign key (customer) references users(id),
  foreign key (event_id) references events(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists reset_tokens (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  customer bigint not null,
  digest varchar(190) not null unique,
  expires datetime not null,
  foreign key (customer) references users(id)
) engine=InnoDB default charset=utf8mb4;
create table if not exists audit_logs (
  id bigint primary key auto_increment,
  created timestamp default current_timestamp,
  actor bigint null,
  action varchar(190) not null,
  resource varchar(190) not null,
  resource_id bigint not null,
  description varchar(190) not null,
  foreign key (actor) references users(id)
) engine=InnoDB default charset=utf8mb4;
