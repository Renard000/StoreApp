import { useMemo } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { Banner } from '../../../domain/Banner';
import { banners } from '../../../bll/store/slices/catalogSlices';
import { FormActions } from '../../components/FormField';
import { ImageInput } from '../../components/ImageInput';
import { useForm } from '../../hooks/useForm';

/** Création si `banner` est absent, modification sinon : un seul formulaire pour les deux. */
export function BannerForm({ banner, onDone, onCancel }) {
  const dispatch = useDispatch();
  const saving = useSelector(banners.selectors.selectSaving);
  const initialValues = useMemo(() => ({ image: banner?.image ?? '' }), [banner]);
  const form = useForm(Banner, initialValues);

  const onSubmit = form.handleSubmit((values) => {
    const action = banner
      ? banners.thunks.update({ id: banner.id, values })
      : banners.thunks.create(values);
    dispatch(action).unwrap().then(onDone, () => {});
  });

  return (
    <form onSubmit={onSubmit} noValidate>
      <ImageInput
        name="image"
        label="Image de la bannière"
        value={form.values.image}
        onChange={form.setField}
        onTouched={form.touch}
        error={form.visibleError('image')}
        help="Format conseillé : 1200 × 400 px (ratio 3:1)."
      />
      <FormActions saving={saving} onCancel={onCancel} submitLabel={banner ? 'Enregistrer' : 'Ajouter la bannière'} />
    </form>
  );
}
