import { TestBed }                         from '@angular/core/testing';
import { HttpClientTestingModule, HttpTestingController } from '@angular/common/http/testing';
import { ActivityService }                 from './activity.service';
import { ApiResponse }                     from '../models/api.models';
import { Activity, ActivityRequest, Task, TaskRequest } from '../models/activity.models';

function makeResponse<T>(data: T): ApiResponse<T> {
  return { status: 'success', data, meta: { requestId: 'r', timestamp: '', apiVersion: '1', tenantId: 't', processingMs: 0 } };
}

const mockActivity: Activity = {
  id: 'act-1', activityType: 'CALL', subject: 'Follow-up call',
  completed: false, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
};

const mockTask: Task = {
  id: 'task-1', title: 'Send proposal', status: 'OPEN', priority: 'MEDIUM',
  createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z',
};

describe('ActivityService', () => {
  let svc: ActivityService;
  let http: HttpTestingController;
  const BASE = '/api/v1/activities';

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [HttpClientTestingModule] });
    svc  = TestBed.inject(ActivityService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  describe('Activities', () => {
    it('list() calls GET /activities', () => {
      svc.list().subscribe();
      const req = http.expectOne(r => r.url === BASE);
      expect(req.request.method).toBe('GET');
      req.flush(makeResponse([mockActivity]));
    });

    it('list() passes entityType and entityId params', () => {
      svc.list({ entityType: 'LEAD', entityId: 'lead-1' }).subscribe();
      const req = http.expectOne(r => r.url === BASE);
      expect(req.request.params.get('entityType')).toBe('LEAD');
      expect(req.request.params.get('entityId')).toBe('lead-1');
      req.flush(makeResponse([]));
    });

    it('getById() returns activity data', () => {
      let result: Activity | undefined;
      svc.getById('act-1').subscribe(a => result = a);
      const req = http.expectOne(`${BASE}/act-1`);
      req.flush(makeResponse(mockActivity));
      expect(result).toEqual(mockActivity);
    });

    it('create() calls POST /activities', () => {
      const body: ActivityRequest = { activityType: 'CALL', subject: 'Follow-up' };
      svc.create(body).subscribe();
      const req = http.expectOne(BASE);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(body);
      req.flush(makeResponse(mockActivity));
    });

    it('complete() calls POST /activities/:id/complete', () => {
      svc.complete('act-1').subscribe();
      const req = http.expectOne(`${BASE}/act-1/complete`);
      expect(req.request.method).toBe('POST');
      req.flush(makeResponse(mockActivity));
    });

    it('delete() calls DELETE /activities/:id', () => {
      svc.delete('act-1').subscribe();
      const req = http.expectOne(`${BASE}/act-1`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null);
    });

    it('uploadAttachment() sends FormData to POST /activities/:id/attachments', () => {
      const file = new File(['content'], 'test.pdf', { type: 'application/pdf' });
      svc.uploadAttachment('act-1', file).subscribe();
      const req = http.expectOne(`${BASE}/act-1/attachments`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body instanceof FormData).toBeTrue();
      req.flush(makeResponse({ id: 'att-1', activityId: 'act-1', fileName: 'test.pdf', contentType: 'application/pdf', fileSizeBytes: 7, virusScanned: false, virusFree: false, createdAt: '' }));
    });

    it('deleteAttachment() calls DELETE /activities/:actId/attachments/:attId', () => {
      svc.deleteAttachment('act-1', 'att-1').subscribe();
      const req = http.expectOne(`${BASE}/act-1/attachments/att-1`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null);
    });
  });

  describe('Tasks', () => {
    it('listTasks() calls GET /activities/tasks', () => {
      svc.listTasks().subscribe();
      const req = http.expectOne(r => r.url === `${BASE}/tasks`);
      expect(req.request.method).toBe('GET');
      req.flush(makeResponse([mockTask]));
    });

    it('createTask() calls POST /activities/tasks', () => {
      const body: TaskRequest = { title: 'Send proposal' };
      svc.createTask(body).subscribe();
      const req = http.expectOne(`${BASE}/tasks`);
      expect(req.request.method).toBe('POST');
      req.flush(makeResponse(mockTask));
    });

    it('completeTask() calls POST /activities/tasks/:id/complete', () => {
      svc.completeTask('task-1').subscribe();
      const req = http.expectOne(`${BASE}/tasks/task-1/complete`);
      expect(req.request.method).toBe('POST');
      req.flush(makeResponse(mockTask));
    });

    it('deleteTask() calls DELETE /activities/tasks/:id', () => {
      svc.deleteTask('task-1').subscribe();
      const req = http.expectOne(`${BASE}/tasks/task-1`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null);
    });
  });
});
