import { useCallback, useMemo, useState } from 'react';

/**
 * État d'un formulaire validé par une entité du domaine.
 * Les règles restent dans le domaine (ex. Product.validate()), le hook ne fait que les afficher.
 * Les erreurs n'apparaissent qu'après avoir quitté un champ ou tenté l'envoi.
 *
 * @param EntityClass classe du domaine qui possède validate()
 * @param initialValues objet constant (défini hors du composant ou mémoïsé)
 */
export function useForm(EntityClass, initialValues) {
  const [values, setValues] = useState(initialValues);
  const [touched, setTouched] = useState({});
  const [submitted, setSubmitted] = useState(false);

  const errors = useMemo(() => new EntityClass(values).validate(), [EntityClass, values]);
  const isValid = Object.keys(errors).length === 0;

  // Gestionnaires stables : les champs mémoïsés (React.memo) ne se redessinent pas pour rien.
  const handleChange = useCallback((event) => {
    const { name, value, type, checked } = event.target;
    setValues((current) => ({ ...current, [name]: type === 'checkbox' ? checked : value }));
  }, []);

  const handleBlur = useCallback((event) => {
    const { name } = event.target;
    setTouched((current) => (current[name] ? current : { ...current, [name]: true }));
  }, []);

  const setField = useCallback((name, value) => {
    setValues((current) => ({ ...current, [name]: value }));
  }, []);

  /** Pour les champs qui ne sont pas des <input> classiques (choix d'image, liste d'images…). */
  const touch = useCallback((name) => {
    setTouched((current) => (current[name] ? current : { ...current, [name]: true }));
  }, []);

  const visibleError = (name) => (submitted || touched[name] ? errors[name] : undefined);

  const handleSubmit = (onValid) => (event) => {
    event.preventDefault();
    setSubmitted(true);
    if (isValid) onValid(values);
  };

  return { values, errors, isValid, visibleError, handleChange, handleBlur, setField, touch, handleSubmit };
}
