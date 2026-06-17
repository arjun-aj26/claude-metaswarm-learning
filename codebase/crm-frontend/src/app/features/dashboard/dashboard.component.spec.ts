import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { RouterTestingModule }                        from '@angular/router/testing';
import { of }                                        from 'rxjs';
import { DashboardComponent }                        from './dashboard.component';
import { LeadService }                               from '../../core/services/lead.service';
import { OpportunityService }                        from '../../core/services/opportunity.service';
import { ActivityService }                           from '../../core/services/activity.service';
import { NoopAnimationsModule }                      from '@angular/platform-browser/animations';
import { ApiResponse }                               from '../../core/models/api.models';
import { Lead }                                      from '../../core/models/lead.models';
import { Opportunity }                               from '../../core/models/opportunity.models';
import { Activity }                                  from '../../core/models/activity.models';

function makeResponse<T>(data: T, totalElements = 0): ApiResponse<T> {
  return {
    status: 'success', data,
    meta: {
      requestId: 'r', timestamp: '', apiVersion: '1', tenantId: 't', processingMs: 0,
      pagination: { page: 1, pageSize: 5, totalPages: 1, totalElements, hasNext: false, hasPrevious: false },
    },
  };
}

const mockLead: Lead = {
  id: 'l1', firstName: 'Alice', lastName: 'B', fullName: 'Alice B',
  status: 'NEW', converted: false, doNotCall: false, doNotEmail: false,
  createdAt: '', updatedAt: '',
};

const mockOpp: Opportunity = {
  id: 'o1', name: 'Deal', accountId: 'a1', pipelineId: 'p1', pipelineName: 'Sales',
  stageId: 's1', stageName: 'Proposal', stageProbability: 50, amount: 50000,
  forecastCategory: 'PIPELINE', createdAt: '', updatedAt: '',
};

const mockActivity: Activity = {
  id: 'ac1', activityType: 'CALL', subject: 'Hello', activityDate: new Date().toISOString(),
  completed: false, createdAt: '', updatedAt: '',
};

describe('DashboardComponent', () => {
  let fixture: ComponentFixture<DashboardComponent>;
  let component: DashboardComponent;
  let mockLeadSvc: jasmine.SpyObj<LeadService>;
  let mockOppSvc: jasmine.SpyObj<OpportunityService>;
  let mockActSvc: jasmine.SpyObj<ActivityService>;

  beforeEach(async () => {
    mockLeadSvc = jasmine.createSpyObj('LeadService', ['list']);
    mockOppSvc  = jasmine.createSpyObj('OpportunityService', ['list']);
    mockActSvc  = jasmine.createSpyObj('ActivityService', ['list']);

    mockLeadSvc.list.and.returnValue(of(makeResponse([mockLead], 15)));
    mockOppSvc.list.and.returnValue(of(makeResponse([mockOpp])));
    mockActSvc.list.and.returnValue(of(makeResponse([mockActivity], 7)));

    await TestBed.configureTestingModule({
      imports: [DashboardComponent, RouterTestingModule, NoopAnimationsModule],
      providers: [
        { provide: LeadService,        useValue: mockLeadSvc },
        { provide: OpportunityService, useValue: mockOppSvc },
        { provide: ActivityService,    useValue: mockActSvc },
      ],
    }).compileComponents();

    fixture   = TestBed.createComponent(DashboardComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('creates', () => expect(component).toBeTruthy());

  it('loads all three data sources on init', fakeAsync(() => {
    tick();
    expect(mockLeadSvc.list).toHaveBeenCalled();
    expect(mockOppSvc.list).toHaveBeenCalled();
    expect(mockActSvc.list).toHaveBeenCalled();
  }));

  it('sets totalLeads from pagination meta', fakeAsync(() => {
    tick();
    expect(component.totalLeads()).toBe(15);
  }));

  it('sets recentLeads signal', fakeAsync(() => {
    tick();
    expect(component.recentLeads().length).toBe(1);
    expect(component.recentLeads()[0].id).toBe('l1');
  }));

  it('calculates pipelineValue from opportunities', fakeAsync(() => {
    tick();
    expect(component.pipelineValue()).toBe(50000);
  }));

  it('sets activitiesThisWeek from pagination meta', fakeAsync(() => {
    tick();
    expect(component.activitiesThisWeek()).toBe(7);
  }));

  it('statusClass() returns correct color for each status', () => {
    expect(component.statusClass('NEW')).toBe('blue');
    expect(component.statusClass('QUALIFIED')).toBe('green');
    expect(component.statusClass('UNQUALIFIED')).toBe('red');
    expect(component.statusClass('CONVERTED')).toBe('purple');
    expect(component.statusClass('WORKING')).toBe('orange');
    expect(component.statusClass('RECYCLED')).toBe('default');
    expect(component.statusClass('UNKNOWN')).toBe('default');
  });

  it('scoreClass() returns correct tier', () => {
    expect(component.scoreClass(70)).toBe('high');
    expect(component.scoreClass(50)).toBe('mid');
    expect(component.scoreClass(20)).toBe('low');
  });

  it('activityIcon() returns phone for CALL', () => {
    expect(component.activityIcon('CALL')).toBe('phone');
  });

  it('activityIcon() returns calendar as fallback', () => {
    expect(component.activityIcon('UNKNOWN')).toBe('calendar');
  });
});
