import { createContext, useContext } from 'react';

const ServicesContext = createContext(null);

/** La valeur est créée une seule fois (Main.jsx) : aucun nouveau rendu provoqué par ce contexte. */
export const ServicesProvider = ServicesContext.Provider;

export function useServices() {
  const services = useContext(ServicesContext);
  if (!services) throw new Error('useServices() doit être utilisé à l’intérieur de <ServicesProvider>.');
  return services;
}
