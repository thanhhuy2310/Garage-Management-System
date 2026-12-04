import 'package:garage_customer_mobile/models/appointment.dart';
import 'package:garage_customer_mobile/models/customer_notification.dart';
import 'package:garage_customer_mobile/models/customer_profile.dart';
import 'package:garage_customer_mobile/models/home_summary.dart';
import 'package:garage_customer_mobile/models/quotation.dart';
import 'package:garage_customer_mobile/models/user_session.dart';
import 'package:garage_customer_mobile/models/vehicle.dart';
import 'package:garage_customer_mobile/services/appointment_service.dart';
import 'package:garage_customer_mobile/services/auth_service.dart';
import 'package:garage_customer_mobile/services/home_service.dart';
import 'package:garage_customer_mobile/services/notification_service.dart';
import 'package:garage_customer_mobile/services/profile_service.dart';
import 'package:garage_customer_mobile/services/quotation_service.dart';
import 'package:garage_customer_mobile/services/vehicle_service.dart';

/// Test-only fakes. Production code in `lib/` always uses authenticated API adapters.
class MockAuthService implements AuthService {
  const MockAuthService();

  @override
  Future<UserSession> login({
    required String username,
    required String password,
  }) async {
    if (username.trim().isEmpty || password.isEmpty) {
      throw const AuthException('Vui lòng nhập tên đăng nhập và mật khẩu.');
    }
    return UserSession(
      accessToken: 'test-token',
      accountId: 9,
      username: username.trim(),
      customerId: 1,
    );
  }

  @override
  Future<void> logout(UserSession session) async {}
}

class MockHomeService implements HomeService {
  const MockHomeService();

  @override
  Future<CustomerProfile> getProfile(int customerId) async => CustomerProfile(
    id: customerId,
    fullName: 'Nguyễn Văn An',
    phone: '0901234567',
    email: 'nguyenvanan@example.invalid',
    address: 'TP. Hồ Chí Minh',
  );

  @override
  Future<HomeSummary> getSummary(int customerId) async => const HomeSummary(
    vehicleCount: 2,
    upcomingAppointment: '08:30, 28/09/2026',
    activeRepairCount: 1,
    pendingQuotationCount: 1,
    unreadNotificationCount: 2,
  );
}

class MockVehicleService implements VehicleService {
  final List<Vehicle> _vehicles = [
    const Vehicle(
      id: 1,
      customerId: 1,
      plate: '51G-123.45',
      brand: 'Toyota',
      model: 'Camry',
      year: 2020,
      mileage: 45200,
    ),
  ];

  @override
  Future<List<Vehicle>> getVehicles(int customerId) async =>
      List.unmodifiable(_vehicles.where((item) => item.customerId == customerId));

  @override
  Future<Vehicle> addVehicle(int customerId, VehicleInput input) async {
    final vehicle = Vehicle(
      id: _vehicles.length + 1,
      customerId: customerId,
      plate: input.plate.trim().toUpperCase(),
      brand: input.brand.trim(),
      model: input.model.trim(),
      year: input.year,
      mileage: input.mileage,
    );
    _vehicles.add(vehicle);
    return vehicle;
  }
}

class MockAppointmentService implements AppointmentService {
  static const service = GarageServiceItem(
    id: 1,
    name: 'Bảo dưỡng định kỳ',
    category: 'Bảo dưỡng',
    price: 250000,
    description: 'Kiểm tra và bảo dưỡng tổng quát.',
  );
  final List<Appointment> _appointments = [];

  @override
  Future<List<GarageServiceItem>> getServices() async => const [service];

  @override
  Future<List<Appointment>> getAppointments(int customerId) async =>
      List.unmodifiable(_appointments.where((item) => item.vehicle.customerId == customerId));

  @override
  Future<BookingAvailability> getAvailability(DateTime date) async =>
      const BookingAvailability(availableSlots: ['08:00', '08:30'], fullyBooked: false);

  @override
  Future<Appointment> createAppointment(AppointmentInput input) async {
    final item = Appointment(
      id: 'LH${_appointments.length + 1}',
      vehicle: input.vehicle,
      service: input.service,
      date: input.date,
      time: input.time,
      status: AppointmentStatus.pending,
      note: input.note,
    );
    _appointments.add(item);
    return item;
  }
}

class MockQuotationService implements QuotationService {
  final List<Quotation> _items = [
    Quotation(
      id: 'BG-2026-018',
      vehicle: const Vehicle(
        id: 1,
        customerId: 1,
        plate: '51G-123.45',
        brand: 'Toyota',
        model: 'Camry',
        year: 2020,
        mileage: 45200,
      ),
      service: MockAppointmentService.service,
      createdAt: DateTime(2026, 9, 20),
      status: QuotationStatus.pending,
      lines: const [
        QuotationLine(name: 'Công bảo dưỡng', quantity: 1, unitPrice: 250000),
      ],
    ),
  ];

  @override
  Future<List<Quotation>> getQuotations(int customerId) async =>
      List.unmodifiable(_items.where((item) => item.vehicle.customerId == customerId));

  @override
  Future<Quotation> updateStatus(
    String id,
    QuotationStatus status, {
    int? version,
    String? reason,
  }) async {
    final index = _items.indexWhere((item) => item.id == id);
    final updated = _items[index].copyWith(status: status);
    _items[index] = updated;
    return updated;
  }
}

class MockNotificationService implements NotificationService {
  int? _customerId;
  final List<CustomerNotification> _items = [
    CustomerNotification(
      id: 1,
      title: 'Lịch hẹn đã được xác nhận',
      message: 'Lịch hẹn của bạn đã được gara xác nhận.',
      createdAt: DateTime(2026, 9, 20, 8),
      type: CustomerNotificationType.appointment,
      isRead: false,
    ),
  ];

  @override
  Future<List<CustomerNotification>> getNotifications(int customerId) async {
    _customerId = customerId;
    return customerId == 1 ? List.unmodifiable(_items) : const [];
  }

  @override
  Future<CustomerNotification> markRead(int id) async {
    final index = _items.indexWhere((item) => item.id == id);
    _items[index] = _items[index].copyWith(isRead: true);
    return _items[index];
  }

  @override
  Future<List<CustomerNotification>> markAllRead() async {
    if (_customerId != 1) return const [];
    for (var index = 0; index < _items.length; index++) {
      _items[index] = _items[index].copyWith(isRead: true);
    }
    return List.unmodifiable(_items);
  }
}

class MockProfileService implements ProfileService {
  @override
  Future<CustomerProfile> updateProfile(CustomerProfile profile) async => profile;

  @override
  Future<void> changePassword({
    required String currentPassword,
    required String newPassword,
  }) async {}
}
