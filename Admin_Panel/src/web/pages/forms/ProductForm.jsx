import { useCallback, useMemo } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { MAX_PRODUCT_IMAGES, Product } from '../../../domain/Product';
import { categories, subCategories } from '../../../bll/store/slices/catalogSlices';
import { createProduct, selectProductsSaving, updateProduct } from '../../../bll/store/slices/productsSlice';
import { FormActions, FormField } from '../../components/FormField';
import { ImageListInput } from '../../components/ImageListInput';
import { useAutoFetch } from '../../hooks/useAutoFetch';
import { useForm } from '../../hooks/useForm';

export function ProductForm({ product, onDone, onCancel }) {
  const dispatch = useDispatch();
  const saving = useSelector(selectProductsSaving);
  const initialValues = useMemo(() => ({
    name: product?.name ?? '',
    price: product?.price ?? '',
    quantity: product?.quantity ?? '',
    description: product?.description ?? '',
    category: product?.category ?? '',
    subCategory: product?.subCategory ?? '',
    images: product?.images ?? [],
  }), [product]);
  const form = useForm(Product, initialValues);
  const { values, setField } = form;

  // Les catégories viennent du cache Redux si elles sont déjà chargées.
  useAutoFetch(categories.thunks.fetchAll);
  const categoryList = useSelector(categories.selectors.selectAll);

  // Les sous-catégories dépendent de la catégorie choisie.
  useAutoFetch(subCategories.thunks.fetchAll, { categoryName: values.category }, { enabled: Boolean(values.category) });
  const allSubCategories = useSelector(subCategories.selectors.selectAll);
  const subStatus = useSelector(subCategories.selectors.selectStatus);
  const subCategoryList = useMemo(
    () => allSubCategories.filter((sub) => sub.categoryName === values.category),
    [allSubCategories, values.category],
  );

  const handleCategoryChange = useCallback((event) => {
    setField('category', event.target.value);
    setField('subCategory', ''); // l'ancienne sous-catégorie n'appartient plus à la catégorie
  }, [setField]);

  const onSubmit = form.handleSubmit((formValues) => {
    const action = product ? updateProduct({ id: product.id, values: formValues }) : createProduct(formValues);
    dispatch(action).unwrap().then(onDone, () => {});
  });

  return (
    <form onSubmit={onSubmit} noValidate>
      <FormField
        label="Nom du produit"
        name="name"
        placeholder="Ex. Écouteurs sans fil"
        value={values.name}
        onChange={form.handleChange}
        onBlur={form.handleBlur}
        error={form.visibleError('name')}
      />

      <div className="row g-3">
        <FormField
          className="col-sm-6"
          label="Prix ($ CA)"
          name="price"
          type="number"
          inputMode="decimal"
          min="0"
          step="0.01"
          placeholder="0,00"
          value={values.price}
          onChange={form.handleChange}
          onBlur={form.handleBlur}
          error={form.visibleError('price')}
        />
        <FormField
          className="col-sm-6"
          label="Quantité en stock"
          name="quantity"
          type="number"
          inputMode="numeric"
          min="0"
          step="1"
          placeholder="0"
          value={values.quantity}
          onChange={form.handleChange}
          onBlur={form.handleBlur}
          error={form.visibleError('quantity')}
        />
      </div>

      <div className="row g-3">
        <FormField
          as="select"
          className="col-sm-6"
          label="Catégorie"
          name="category"
          value={values.category}
          onChange={handleCategoryChange}
          onBlur={form.handleBlur}
          error={form.visibleError('category')}
        >
          <option value="">Choisir…</option>
          {categoryList.map((category) => (
            <option key={category.id} value={category.name}>{category.name}</option>
          ))}
        </FormField>
        <FormField
          as="select"
          className="col-sm-6"
          label="Sous-catégorie"
          name="subCategory"
          value={values.subCategory}
          onChange={form.handleChange}
          onBlur={form.handleBlur}
          error={form.visibleError('subCategory')}
          disabled={!values.category || subStatus === 'loading'}
          help={values.category && subStatus === 'succeeded' && subCategoryList.length === 0
            ? 'Aucune sous-catégorie : créez-en une d’abord.'
            : undefined}
        >
          <option value="">{subStatus === 'loading' ? 'Chargement…' : 'Choisir…'}</option>
          {subCategoryList.map((sub) => (
            <option key={sub.id} value={sub.name}>{sub.name}</option>
          ))}
        </FormField>
      </div>

      <FormField
        as="textarea"
        label="Description"
        name="description"
        rows={3}
        placeholder="Décrivez le produit en quelques phrases."
        value={values.description}
        onChange={form.handleChange}
        onBlur={form.handleBlur}
        error={form.visibleError('description')}
      />

      <ImageListInput
        name="images"
        label="Images"
        value={values.images}
        onChange={setField}
        onTouched={form.touch}
        error={form.visibleError('images')}
        max={MAX_PRODUCT_IMAGES}
      />

      <FormActions saving={saving} onCancel={onCancel} submitLabel={product ? 'Enregistrer' : 'Ajouter le produit'} />
    </form>
  );
}
