import { lazy, Suspense } from 'react';
import { useSelector } from 'react-redux';
import { BrowserRouter, Redirect, Route, Switch, useLocation } from 'react-router-dom';
import { selectCurrentUser } from '../bll/store/slices/authSlice';
import { ErrorBoundary } from './components/ErrorBoundary';
import { PageLoader } from './components/States';
import { Toaster } from './components/Toaster';
import { AdminLayout } from './layout/AdminLayout';

// Découpage du code : chaque page est un fichier JS séparé, téléchargé seulement quand on l'ouvre.
const LoginPage = lazy(() => import(/* webpackChunkName: "login" */ './pages/LoginPage'));
const DashboardPage = lazy(() => import(/* webpackChunkName: "dashboard" */ './pages/DashboardPage'));
const ProductsPage = lazy(() => import(/* webpackChunkName: "products" */ './pages/ProductsPage'));
const CategoriesPage = lazy(() => import(/* webpackChunkName: "categories" */ './pages/CategoriesPage'));
const SubCategoriesPage = lazy(() => import(/* webpackChunkName: "subcategories" */ './pages/SubCategoriesPage'));
const BannersPage = lazy(() => import(/* webpackChunkName: "banners" */ './pages/BannersPage'));
const LivePage = lazy(() => import(/* webpackChunkName: "live" */ './pages/LivePage'));
const UsersPage = lazy(() => import(/* webpackChunkName: "users" */ './pages/UsersPage'));
const UserDetailPage = lazy(() => import(/* webpackChunkName: "user" */ './pages/UserDetailPage'));
const ApplicationsPage = lazy(() => import(/* webpackChunkName: "applications" */ './pages/ApplicationsPage'));
const RefundsPage = lazy(() => import(/* webpackChunkName: "refunds" */ './pages/RefundsPage'));
const ModerationPage = lazy(() => import(/* webpackChunkName: "moderation" */ './pages/ModerationPage'));
const MapPage = lazy(() => import(/* webpackChunkName: "map" */ './pages/MapPage'));
const TrendsPage = lazy(() => import(/* webpackChunkName: "trends" */ './pages/TrendsPage'));
const DeletionsPage = lazy(() => import(/* webpackChunkName: "deletions" */ './pages/DeletionsPage'));
const NotFoundPage = lazy(() => import(/* webpackChunkName: "not-found" */ './pages/NotFoundPage'));

function PrivateArea() {
  const { pathname } = useLocation();
  return (
    <AdminLayout>
      <ErrorBoundary resetKey={pathname}>
        {/* Suspense à l'intérieur du layout : le menu reste affiché pendant le chargement d'une page. */}
        <Suspense fallback={<PageLoader />}>
          <Switch>
            <Route exact path="/" component={DashboardPage} />
            <Route path="/products" component={ProductsPage} />
            <Route path="/categories" component={CategoriesPage} />
            <Route path="/subcategories" component={SubCategoriesPage} />
            <Route path="/banners" component={BannersPage} />
            <Route path="/live" component={LivePage} />
            <Route exact path="/users" component={UsersPage} />
            <Route path="/users/:id" component={UserDetailPage} />
            <Route path="/applications" component={ApplicationsPage} />
            <Route path="/refunds" component={RefundsPage} />
            <Route path="/moderation" component={ModerationPage} />
            <Route path="/map" component={MapPage} />
            <Route path="/trends" component={TrendsPage} />
            <Route path="/deletions" component={DeletionsPage} />
            <Route component={NotFoundPage} />
          </Switch>
        </Suspense>
      </ErrorBoundary>
    </AdminLayout>
  );
}

function AppRoutes() {
  const user = useSelector(selectCurrentUser);
  return (
    <Suspense fallback={<PageLoader />}>
      <Switch>
        <Route
          path="/login"
          render={({ location }) => (user ? <Redirect to={location.state?.from ?? '/'} /> : <LoginPage />)}
        />
        <Route
          render={({ location }) => (user
            ? <PrivateArea />
            : <Redirect to={{ pathname: '/login', state: { from: location } }} />)}
        />
      </Switch>
    </Suspense>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <ErrorBoundary>
        <AppRoutes />
      </ErrorBoundary>
      <Toaster />
    </BrowserRouter>
  );
}
