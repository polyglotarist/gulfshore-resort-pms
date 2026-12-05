import { Department, Shift } from '../core/api/models';

export const DEPARTMENTS: { value: Department; label: string }[] = [
  { value: 'MANAGEMENT', label: 'Management' },
  { value: 'FRONT_OFFICE', label: 'Front office' },
  { value: 'HOUSEKEEPING', label: 'Housekeeping' },
  { value: 'FOOD_AND_BEVERAGE', label: 'Food & beverage' },
  { value: 'SPA', label: 'Spa' },
  { value: 'CONCIERGE', label: 'Concierge' },
];

export function departmentLabel(department: Department): string {
  return DEPARTMENTS.find((d) => d.value === department)!.label;
}

/** "07:00:00" or "07:00" to minutes after midnight. */
function minutes(time: string): number {
  const [h, m] = time.split(':').map(Number);
  return h * 60 + m;
}

/** "HH:mm" */
export function hhmm(time: string): string {
  return time.slice(0, 5);
}

/** As the API decides it: an end time before the start time is on the next day. */
export function endsNextDay(start: string, end: string): boolean {
  return minutes(end) < minutes(start);
}

/** Length in hours, overnight shifts included; 0 when start equals end. */
export function shiftHours(start: string, end: string): number {
  const diff = minutes(end) - minutes(start);
  return (diff < 0 ? diff + 24 * 60 : diff) / 60;
}

export function shiftLabel(shift: Shift): string {
  return `${hhmm(shift.startTime)}–${hhmm(shift.endTime)}${shift.endsNextDay ? ' (+1)' : ''}`;
}

/** Monday of the week the date is in. */
export function weekStart(date: Date): Date {
  const monday = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  monday.setDate(monday.getDate() - ((monday.getDay() + 6) % 7));
  return monday;
}
