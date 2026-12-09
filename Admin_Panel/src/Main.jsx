// Seules les feuilles de style réellement utilisées : le cœur de Font Awesome + le style « solid ».
// (all.min.css chargerait aussi les polices « brands » et « regular », inutiles ici.)
import 'bootstrap/dist/css/bootstrap.min.css';
import '@fortawesome/fontawesome-free/css/fontawesome.min.css';
import '@fortawesome/fontawesome-free/css/solid.min.css';
import './style.css';

import { render } from 'react-dom';
import { Provider } from 'react-redux';
import { createContainer } from './container';
import { ServicesProvider } from './web/context/ServicesContext';
import App from './web/App';

// Créés UNE seule fois, hors de React : aucun objet recréé à chaque rendu.
const { store, services } = createContainer();

render(
  <Provider store={store}>
    <ServicesProvider value={services}>
      <App />
    </ServicesProvider>
  </Provider>,
  document.getElementById('root'),
);
