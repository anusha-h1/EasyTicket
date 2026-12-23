# EasyTicket relationships
```mermaid
erDiagram
  roles ||--o{ users : role
  users ||--o| organizers : owner
  users ||--o{ venues : owner
  venues ||--o{ seats : venue
  users ||--o{ events : owner
  categories ||--o{ events : category
  events ||--o{ shows : event_id
  venues ||--o{ shows : venue
  users ||--o{ bookings : customer
  shows ||--o{ bookings : show_id
  shows ||--o{ show_seats : show_id
  seats ||--o{ show_seats : seat
  bookings |o--o{ show_seats : booking
  bookings ||--o{ booking_seats : booking
  show_seats ||--o{ booking_seats : inventory
  bookings ||--o| payments : booking
  booking_seats ||--o| tickets : item
  payments ||--o| refunds : payment
  users ||--o{ reviews : customer
  events ||--o{ reviews : event_id
  users ||--o{ wishlist : customer
  events ||--o{ wishlist : event_id
  users ||--o{ notifications : recipient
  events |o--o{ coupons : event_id
  coupons ||--o{ coupon_usage : coupon
  bookings ||--o| coupon_usage : booking
  users ||--o{ waiting_list : customer
  shows ||--o{ waiting_list : show_id
  users ||--o{ recently_viewed : customer
  events ||--o{ recently_viewed : event_id
  users ||--o{ reset_tokens : customer
  users |o--o{ audit_logs : actor
```
