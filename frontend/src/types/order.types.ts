import type { Role } from './api.types';

export interface CartItemResponse {
  foodItemId: string;
  foodItemName: string;
  quantity: number;
  unitPrice: number;
  lineSubtotal: number;
}

export interface CartResponse {
  id: string | null;
  customerId: string;
  restaurantId: string | null;
  restaurantName: string | null;
  items: CartItemResponse[];
  subtotal: number;
  totalItemCount: number;
  totalAmount: number;
  version: number | null;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface AddToCartRequest {
  foodItemId: string;
  quantity: number;
}

export interface UpdateCartItemRequest {
  quantity: number;
}

export type OrderStatus =
  | 'PLACED'
  | 'CONFIRMED'
  | 'PREPARING'
  | 'READY_FOR_PICKUP'
  | 'OUT_FOR_DELIVERY'
  | 'DELIVERED'
  | 'CANCELLED'
  | 'REJECTED';

export type PaymentStatus =
  | 'PENDING'
  | 'PAID'
  | 'PARTIALLY_REFUNDED'
  | 'FAILED'
  | 'REFUNDED';

export type DeliveryAssignmentStatus =
  | 'PENDING_ASSIGNMENT'
  | 'ASSIGNED'
  | 'ACCEPTED'
  | 'REJECTED'
  | 'PICKED_UP'
  | 'DELIVERED'
  | 'CANCELLED'
  | 'EXPIRED';

export type VehicleType = 'BICYCLE' | 'BIKE' | 'SCOOTER' | 'EV_SCOOTER' | 'CAR';

export interface DeliveryAddressRequest {
  recipientName: string;
  contactPhone: string;
  addressLine1: string;
  addressLine2?: string;
  locality?: string;
  city: string;
  state: string;
  postalCode: string;
  country?: string;
}

export interface DeliveryAddressResponse {
  recipientName: string;
  contactPhone: string;
  addressLine1: string;
  addressLine2: string | null;
  locality: string | null;
  city: string;
  state: string;
  postalCode: string;
  country: string;
}

export interface PlaceOrderRequest {
  deliveryAddress: DeliveryAddressRequest;
  customerNotes?: string;
  idempotencyKey?: string;
}

export interface CancelOrderRequest {
  reason?: string;
}

export interface OrderItemResponse {
  foodItemId: string;
  foodItemName: string;
  category: string;
  vegetarian: boolean;
  unitPrice: number;
  quantity: number;
  itemSubtotal: number;
}

export interface OrderStatusHistoryResponse {
  previousStatus: OrderStatus | null;
  newStatus: OrderStatus;
  changedByUserId: string;
  changedByRole: Role;
  timestamp: string;
  note: string | null;
}

export interface OrderResponse {
  id: string;
  orderNumber: string;
  customerId: string;
  restaurantId: string;
  restaurantName: string;
  items: OrderItemResponse[];
  itemTotal: number;
  deliveryFee: number;
  taxAmount: number;
  grandTotal: number;
  currency: string;
  deliveryAddress: DeliveryAddressResponse;
  customerNotes: string | null;
  paymentStatus: PaymentStatus;
  refundedAmount: number;
  activePaymentId: string | null;
  orderStatus: OrderStatus;
  statusHistory: OrderStatusHistoryResponse[];
  version: number | null;
  createdAt: string;
  updatedAt: string;
}

export interface OrderTrackingResponse {
  orderId: string;
  orderNumber: string;
  restaurantId: string;
  restaurantName: string;
  currentStatus: OrderStatus;
  paymentStatus: PaymentStatus;
  statusHistory: OrderStatusHistoryResponse[];
  placedAt: string;
  lastUpdatedAt: string;
}

export interface DeliveryPartnerSummaryResponse {
  partnerId: string;
  fullName: string;
  phoneNumber: string;
  vehicleType: VehicleType;
  vehicleNumber: string | null;
  serviceCity: string | null;
}

export interface DeliveryStatusHistoryResponse {
  previousStatus: DeliveryAssignmentStatus | null;
  newStatus: DeliveryAssignmentStatus;
  changedByUserId: string;
  changedByRole: Role;
  timestamp: string;
  note: string | null;
}

export interface OrderDeliveryTrackingResponse {
  orderId: string;
  orderNumber: string;
  orderStatus: OrderStatus;
  assignmentId: string | null;
  assignmentStatus: DeliveryAssignmentStatus | null;
  partner: DeliveryPartnerSummaryResponse | null;
  assignedAt: string | null;
  acceptedAt: string | null;
  pickedUpAt: string | null;
  deliveredAt: string | null;
  liveTrackingAvailable: boolean;
  trackingMessage: string;
  deliveryHistory: DeliveryStatusHistoryResponse[];
}
