export function StaffPagination({ page, size, totalItems, changePage }: {
  page: number
  size: number
  totalItems: number
  changePage: (page: number) => void
}) {
  return (
    <nav className="d-flex flex-wrap align-items-center gap-3 mt-3" aria-label="Result pages">
      <button type="button" className="btn btn-outline-secondary" disabled={page === 0} onClick={() => changePage(page - 1)}>
        Previous
      </button>
      <span>Page {page + 1}</span>
      <button type="button" className="btn btn-outline-secondary" disabled={(page + 1) * size >= totalItems}
        onClick={() => changePage(page + 1)}>Next</button>
    </nav>
  )
}
