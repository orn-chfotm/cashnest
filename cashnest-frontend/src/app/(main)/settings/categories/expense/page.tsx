import { getCategories } from '@/features/category/api/category.server.api';
import { CategoryManageView } from '@/features/category/components/CategoryManage.view';

export default async function ExpenseCategoriesPage() {
  const result = await getCategories('EXPENSE');
  if (!result.ok) {
    return <p role="alert">{result.error.message}</p>;
  }
  return <CategoryManageView type="EXPENSE" categories={result.data} />;
}
