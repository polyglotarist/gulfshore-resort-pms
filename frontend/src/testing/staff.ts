import { Employee, Shift } from '../app/core/api/models';

export function employee(id: number, overrides: Partial<Employee> = {}): Employee {
  return { id, firstName: 'Marisol', lastName: 'Reyes', department: 'HOUSEKEEPING', position: 'Room Attendant', email: null, active: true, ...overrides };
}

export function shift(id: number, employeeId: number, date: string, overrides: Partial<Shift> = {}): Shift {
  return { id, employeeId, employeeName: 'Marisol Reyes', date, startTime: '07:00:00', endTime: '15:00:00', endsNextDay: false, notes: null, ...overrides };
}
