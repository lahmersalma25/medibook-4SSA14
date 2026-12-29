import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ApiService } from './api';
import { AuthService, jetonInterceptor } from './auth';

describe('ApiService et jeton', () => {
  let http: HttpTestingController;
  const attendre = () => new Promise((r) => setTimeout(r));

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([jetonInterceptor])), provideHttpClientTesting(),
        { provide: AuthService, useValue: { token: async () => 'abc' } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('passe par la Gateway, avec le jeton et sans les filtres vides', async () => {
    TestBed.inject(ApiService).medecins({ nom: '', ville: 'Tunis', inclureInactifs: false, page: 0 }).subscribe();
    await attendre();
    const r = http.expectOne('http://localhost:8085/api/medecins?ville=Tunis&page=0');
    expect(r.request.headers.get('Authorization')).toBe('Bearer abc');
    r.flush({});
  });

  it("n'envoie jamais le jeton ailleurs qu'à la Gateway", async () => {
    TestBed.inject(HttpClient).get('http://localhost:8085.exemple.tn/x').subscribe();
    await attendre();
    const r = http.expectOne('http://localhost:8085.exemple.tn/x');
    expect(r.request.headers.has('Authorization')).toBe(false);
    r.flush({});
  });

  it('crée en POST et modifie en PUT', async () => {
    const api = TestBed.inject(ApiService);
    api.enregistrerSpecialite(null, { libelle: 'A', description: null }).subscribe();
    api.enregistrerSpecialite(3, { libelle: 'B', description: null }).subscribe();
    await attendre();
    http.expectOne({ method: 'POST', url: 'http://localhost:8085/api/specialites' }).flush({});
    http.expectOne({ method: 'PUT', url: 'http://localhost:8085/api/specialites/3' }).flush({});
  });
});
