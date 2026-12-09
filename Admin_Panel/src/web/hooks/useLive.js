import { useEffect, useRef, useState } from 'react';
import { useServices } from '../context/ServicesContext';

/** S'abonne aux événements en direct ; `types` filtre (ex. ['order_paid']). Désabonnement automatique. */
export function useLiveEvents(listener, types) {
  const { live } = useServices();
  const ref = useRef(listener);
  ref.current = listener;
  const key = (types ?? []).join(',');
  useEffect(() => live.subscribe((event) => {
    if (!key || key.split(',').includes(event.type)) ref.current(event);
  }), [live, key]);
}

export function useLiveStatus() {
  const { live } = useServices();
  const [status, setStatus] = useState(live.status);
  useEffect(() => live.onStatus(setStatus), [live]);
  return status;
}
