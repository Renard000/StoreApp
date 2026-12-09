import { useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { Credentials } from '../../domain/Credentials';
import { selectAuthError, selectAuthStatus, signIn } from '../../bll/store/slices/authSlice';
import { FormField, SubmitButton } from '../components/FormField';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useForm } from '../hooks/useForm';

const INITIAL_VALUES = { email: '', password: '' };
const FEATURES = [
  { icon: 'fa-box-open', text: 'Gérez produits, catégories et stocks' },
  { icon: 'fa-images', text: 'Mettez en avant vos meilleures offres' },
  { icon: 'fa-shield-halved', text: 'Accès sécurisé réservé aux administrateurs' },
];

export default function LoginPage() {
  useDocumentTitle('Connexion');
  const dispatch = useDispatch();
  const loading = useSelector(selectAuthStatus) === 'loading';
  const serverError = useSelector(selectAuthError);
  const form = useForm(Credentials, INITIAL_VALUES);
  const [showPassword, setShowPassword] = useState(false);
  const passwordError = form.visibleError('password');

  const onSubmit = form.handleSubmit((values) => dispatch(signIn(new Credentials(values).toJSON())));

  return (
    <div className="login">
      <section className="login__hero" aria-hidden="true">
        <div className="login__brand">
          <span className="sidebar__logo"><i className="fa-solid fa-store" /></span>
          <span>StoreApp</span>
        </div>
        <div>
          <h2 className="login__headline">Pilotez votre marketplace, simplement.</h2>
          <ul className="login__features">
            {FEATURES.map((f) => (
              <li key={f.icon}><i className={`fa-solid ${f.icon} fa-fw`} />{f.text}</li>
            ))}
          </ul>
        </div>
        <p className="login__foot">© {new Date().getFullYear()} StoreApp</p>
      </section>

      <section className="login__panel">
        <div className="login__card">
          <span className="sidebar__logo d-lg-none mb-4"><i className="fa-solid fa-store" aria-hidden="true" /></span>
          <h1 className="h3 fw-bold mb-1">Connexion</h1>
          <p className="text-body-secondary mb-4">Accès réservé aux administrateurs.</p>

          {serverError && (
            <div className="alert alert-danger d-flex gap-2 align-items-start" role="alert">
              <i className="fa-solid fa-circle-exclamation mt-1" aria-hidden="true" />
              <span>{serverError}</span>
            </div>
          )}

          <form onSubmit={onSubmit} noValidate>
            <FormField
              label="Courriel"
              name="email"
              type="email"
              autoComplete="username"
              inputMode="email"
              placeholder="admin@exemple.com"
              value={form.values.email}
              onChange={form.handleChange}
              onBlur={form.handleBlur}
              error={form.visibleError('email')}
              autoFocus
            />

            <div className="mb-4">
              <label htmlFor="field-password" className="form-label">Mot de passe</label>
              <div className="input-group has-validation">
                <input
                  id="field-password"
                  name="password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  className={`form-control${passwordError ? ' is-invalid' : ''}`}
                  value={form.values.password}
                  onChange={form.handleChange}
                  onBlur={form.handleBlur}
                  aria-invalid={passwordError ? 'true' : undefined}
                  aria-describedby={passwordError ? 'field-password-error' : undefined}
                />
                <button
                  type="button"
                  className="btn btn-outline-secondary"
                  onClick={() => setShowPassword((v) => !v)}
                  aria-label={showPassword ? 'Masquer le mot de passe' : 'Afficher le mot de passe'}
                >
                  <i className={`fa-solid ${showPassword ? 'fa-eye-slash' : 'fa-eye'}`} aria-hidden="true" />
                </button>
                {passwordError && <div id="field-password-error" className="invalid-feedback">{passwordError}</div>}
              </div>
            </div>

            <SubmitButton loading={loading} className="btn btn-primary btn-lg w-100">Se connecter</SubmitButton>
          </form>
        </div>
      </section>
    </div>
  );
}
