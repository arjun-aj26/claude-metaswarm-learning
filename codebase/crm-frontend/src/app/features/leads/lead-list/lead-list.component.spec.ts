import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { Router }                                     from '@angular/router';
import { MatDialog }                                  from '@angular/material/dialog';
import { of }                                         from 'rxjs';
import { LeadListComponent }                         from './lead-list.component';
import { LeadService }                               from '../../../core/services/lead.service';
import { NoopAnimationsModule }                      from '@angular/platform-browser/animations';
import { ApiResponse }                               from '../../../core/models/api.models';
import { Lead }                                      from '../../../core/models/lead.models';

function makePageResponse(data: Lead[]): ApiResponse<Lead[]> {
  return {
    status: 'success', data,
    meta: {
      requestId: 'r', timestamp: '', apiVersion: '1', tenantId: 't', processingMs: 0,
      pagination: { page: 1, pageSize: 20, totalPages: 2, totalElements: 30, hasNext: true, hasPrevious: false },
    },
  };
}

const mockLead: Lead = {
  id: 'lead-1', firstName: 'Jane', lastName: 'Doe', fullName: 'Jane Doe',
  status: 'NEW', converted: false, doNotCall: false, doNotEmail: false,
  createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
};

describe('LeadListComponent', () => {
  let fixture: ComponentFixture<LeadListComponent>;
  let component: LeadListComponent;
  let mockSvc: jasmine.SpyObj<LeadService>;
  let mockDialog: jasmine.SpyObj<MatDialog>;

  beforeEach(async () => {
    mockSvc    = jasmine.createSpyObj('LeadService', ['list', 'delete']);
    mockDialog = jasmine.createSpyObj('MatDialog', ['open']);
    mockSvc.list.and.returnValue(of(makePageResponse([mockLead])));
    mockSvc.delete.and.returnValue(of(void 0));

    await TestBed.configureTestingModule({
      imports: [LeadListComponent, NoopAnimationsModule],
      providers: [
        { provide: LeadService, useValue: mockSvc },
        { provide: MatDialog,   useValue: mockDialog },
        { provide: Router,      useValue: {} },
      ],
    }).compileComponents();

    fixture   = TestBed.createComponent(LeadListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('creates', () => expect(component).toBeTruthy());

  it('loads leads on init', () => {
    expect(mockSvc.list).toHaveBeenCalledOnceWith({ page: 1, pageSize: 20, status: undefined });
    expect(component.leads().length).toBe(1);
    expect(component.leads()[0].id).toBe('lead-1');
  });

  it('sets totalPages from pagination meta', () => {
    expect(component.totalPages()).toBe(2);
  });

  it('increments page and reloads on nextPage()', fakeAsync(() => {
    component.nextPage();
    tick();
    expect(component.page()).toBe(2);
    expect(mockSvc.list).toHaveBeenCalledWith({ page: 2, pageSize: 20, status: undefined });
  }));

  it('does not decrement page below 1 on prevPage()', () => {
    component.prevPage();
    expect(component.page()).toBe(1);
  });

  it('decrements page and reloads on prevPage() when page > 1', fakeAsync(() => {
    component.page.set(2);
    component.prevPage();
    tick();
    expect(component.page()).toBe(1);
  }));

  it('scoreClass() returns high for score >= 70', () => {
    expect(component.scoreClass(70)).toBe('high');
    expect(component.scoreClass(100)).toBe('high');
  });

  it('scoreClass() returns mid for 40-69', () => {
    expect(component.scoreClass(40)).toBe('mid');
    expect(component.scoreClass(69)).toBe('mid');
  });

  it('scoreClass() returns low for score < 40', () => {
    expect(component.scoreClass(0)).toBe('low');
    expect(component.scoreClass(39)).toBe('low');
  });

  it('openCreate() opens LeadFormDialogComponent', () => {
    mockDialog.open.and.returnValue({ afterClosed: () => of(false) } as never);
    component.openCreate();
    expect(mockDialog.open).toHaveBeenCalled();
  });

  it('reloads after dialog returns saved=true', fakeAsync(() => {
    mockDialog.open.and.returnValue({ afterClosed: () => of(true) } as never);
    component.openCreate();
    tick();
    expect(mockSvc.list).toHaveBeenCalledTimes(2);
  }));
});
