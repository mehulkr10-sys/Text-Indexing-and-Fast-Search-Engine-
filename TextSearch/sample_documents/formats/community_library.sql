-- Report circulation and identify overdue items for the community library.
SELECT branch, COUNT(*) AS overdue_loans
FROM circulation
WHERE returned_at IS NULL AND due_date < CURRENT_DATE
GROUP BY branch;
