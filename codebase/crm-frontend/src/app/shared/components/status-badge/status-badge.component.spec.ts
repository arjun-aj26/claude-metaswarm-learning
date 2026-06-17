import { ComponentFixture, TestBed } from '@angular/core/testing';
import { StatusBadgeComponent }      from './status-badge.component';

describe('StatusBadgeComponent', () => {
  let fixture: ComponentFixture<StatusBadgeComponent>;
  let component: StatusBadgeComponent;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [StatusBadgeComponent],
    }).compileComponents();
    fixture   = TestBed.createComponent(StatusBadgeComponent);
    component = fixture.componentInstance;
  });

  it('renders the status label with underscores replaced', () => {
    component.status = 'IN_PROGRESS';
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent.trim()).toBe('IN PROGRESS');
  });

  it('applies blue color class for NEW', () => {
    component.status = 'NEW';
    expect(component.colorClass).toBe('blue');
  });

  it('applies green color class for QUALIFIED', () => {
    component.status = 'QUALIFIED';
    expect(component.colorClass).toBe('green');
  });

  it('applies red color class for UNQUALIFIED', () => {
    component.status = 'UNQUALIFIED';
    expect(component.colorClass).toBe('red');
  });

  it('applies purple color class for CONVERTED', () => {
    component.status = 'CONVERTED';
    expect(component.colorClass).toBe('purple');
  });

  it('applies amber color class for CONTACTED', () => {
    component.status = 'CONTACTED';
    expect(component.colorClass).toBe('amber');
  });

  it('applies green color class for COMPLETED task status', () => {
    component.status = 'COMPLETED';
    expect(component.colorClass).toBe('green');
  });

  it('falls back to default for unknown status', () => {
    component.status = 'UNKNOWN_XYZ';
    expect(component.colorClass).toBe('default');
  });
});
