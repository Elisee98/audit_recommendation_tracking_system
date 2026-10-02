-- Adds OAG (Office of the Auditor General) to the allowed recommendation types.
--
-- The recommendation_type check constraint predates the microservices split: it
-- was inherited from the monolith's baseline schema, so it lives in databases
-- that were baselined by Flyway while V001..V003 never mentioned it.
--
-- Creating a recommendation with recommendation_type = 'OAG' therefore failed at
-- the database with:
--   violates check constraint "audit_recommendations_recommendation_type_check"
--
-- Keep this list in sync with AuditRecommendation.RecommendationType.

ALTER TABLE audit_recommendations
    DROP CONSTRAINT IF EXISTS audit_recommendations_recommendation_type_check;

ALTER TABLE audit_recommendations
    ADD CONSTRAINT audit_recommendations_recommendation_type_check
    CHECK (recommendation_type IN ('IA', 'EA', 'QMS_IA', 'QMS_EA', 'OAG'));