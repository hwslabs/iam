package com.hypto.iam.server.utils

import com.hypto.iam.server.helpers.AbstractContainerBaseTest
import com.hypto.iam.server.helpers.DataSetupHelper
import com.hypto.iam.server.models.PolicyStatement
import com.hypto.iam.server.utils.policy.PolicyBuilder
import com.hypto.iam.server.utils.policy.PolicyRequest
import com.hypto.iam.server.utils.policy.PolicyValidator
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class PolicyValidatorTest : AbstractContainerBaseTest() {
    @Test
    fun `Test policy- allow and deny for same permission, outcome- deny`() {
        val policyHrn = ResourceHrn("orgId", "alice", IamResources.POLICY, "policy1")
        val (resourceHrn, actionHrn) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "data1", "read")
        val policy =
            PolicyBuilder(policyHrn)
                .withStatement(PolicyStatement(resourceHrn, actionHrn, PolicyStatement.Effect.deny))
                .withStatement(PolicyStatement(resourceHrn, actionHrn, PolicyStatement.Effect.allow))

        Assertions.assertFalse(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn, actionHrn.replace("\\$", "$")),
            ),
        )
    }

    @Test
    fun `Test policy- allow for a permission and deny for *, outcome- deny`() {
        val policyHrn = ResourceHrn("orgId", "alice", IamResources.POLICY, "policy1")
        val resourceHrn = ResourceHrn("orgId", "alice", "data1", null).toString()
        val anyResourceHrn = ResourceHrn("orgId", "alice", "*", null).toString()
        val actionHrn = ActionHrn("orgId", "alice", "data1", "read").toString()
        val policy =
            PolicyBuilder(policyHrn)
                .withStatement(PolicyStatement(resourceHrn, actionHrn, PolicyStatement.Effect.allow))
                .withStatement(PolicyStatement(anyResourceHrn, actionHrn, PolicyStatement.Effect.deny))

        Assertions.assertFalse(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn, actionHrn.replace("\\$", "$")),
            ),
        )
    }

    @Test
    fun `Test policy- deny for a permission and allow for *, outcome- deny`() {
        val policyHrn = ResourceHrn("orgId", "alice", IamResources.POLICY, "policy1")
        val resourceHrn = ResourceHrn("orgId", "alice", "data1", null).toString()
        val anyResourceHrn = ResourceHrn("orgId", "alice", "*", null).toString()
        val actionHrn = ActionHrn("orgId", "alice", "*", "read").toString()
        val policy =
            PolicyBuilder(policyHrn)
                .withStatement(PolicyStatement(resourceHrn, actionHrn, PolicyStatement.Effect.deny))
                .withStatement(PolicyStatement(anyResourceHrn, actionHrn, PolicyStatement.Effect.allow))

        Assertions.assertFalse(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn, actionHrn.replace("\\$", "$")),
            ),
        )
    }

    @Test
    fun `Test policy- no matching permission for principal, outcome- deny`() {
        val policyHrn = ResourceHrn("orgId", "alice", IamResources.POLICY, "policy1")
        val policyHrn2 = ResourceHrn("orgId", "bob", IamResources.POLICY, "policy1")

        val (resourceHrn1, actionHrn1) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "data1", "read")
        val (resourceHrn2, actionHrn2) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "data2", "read")
        val (resourceHrn3, actionHrn3) = DataSetupHelper.createResourceActionHrn("orgId", "bob", "data1", "read")
        val policy =
            PolicyBuilder(policyHrn)
                .withStatement(PolicyStatement(resourceHrn1, actionHrn1, PolicyStatement.Effect.deny))
                .withStatement(PolicyStatement(resourceHrn2, actionHrn2, PolicyStatement.Effect.allow))

        Assertions.assertFalse(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn2.toString(), resourceHrn3, actionHrn3.replace("\\$", "$")),
            ),
        )
    }

    @Test
    fun `Test policy- allow permission by exact match, outcome- allow`() {
        val policyHrn = ResourceHrn("orgId", "alice", IamResources.POLICY, "policy1")

        val (resourceHrn1, actionHrn1) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "data1", "read")
        val (resourceHrn2, actionHrn2) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "data2", "read")

        val policy =
            PolicyBuilder(policyHrn)
                .withStatement(PolicyStatement(resourceHrn1, actionHrn1, PolicyStatement.Effect.deny))
                .withStatement(PolicyStatement(resourceHrn2, actionHrn2, PolicyStatement.Effect.allow))

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn2, actionHrn2.replace("\\$", "$")),
            ),
        )
    }

    @Test
    fun `Test policy- allow permission by regex match of resource`() {
        val policyHrn = ResourceHrn("orgId", "alice", IamResources.POLICY, "policy1")
        val (anyResourceHrn, actionHrn) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "*", "read")
        val (resourceHrn1, actionHrn1) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "data1", "read")
        val (resourceHrn2, actionHrn2) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "data2", "read")
        val (resourceHrn3, actionHrn3) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "data3", "read")
        val policy =
            PolicyBuilder(policyHrn)
                .withStatement(PolicyStatement(anyResourceHrn, actionHrn, PolicyStatement.Effect.allow))

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn1.replace(".*", "*"), actionHrn1.replace("\\$", "$")),
            ),
        )

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn2.replace(".*", "*"), actionHrn2.replace("\\$", "$")),
            ),
        )

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn3.replace(".*", "*"), actionHrn3.replace("\\$", "$")),
            ),
        )
    }

    @Test
    fun `Test policy- allow permission by partial regex match of resource`() {
        val policyHrn = ResourceHrn("orgId", "alice", IamResources.POLICY, "policy1")
        val (anyResourceInstanceHrn, actionHrn) =
            DataSetupHelper.createResourceActionHrn(
                "orgId",
                "alice",
                "resource1",
                "read",
                "*",
            )

        val (resourceInstanceHrn1, actionHrn1) =
            DataSetupHelper.createResourceActionHrn(
                "orgId",
                "alice",
                "resource1",
                "read",
                "instance1",
            )

        val (resourceInstanceHrn2, actionHrn2) =
            DataSetupHelper.createResourceActionHrn(
                "orgId",
                "alice",
                "resource1",
                "read",
                "instance2",
            )

        val (resourceInstanceHrn3, actionHrn3) =
            DataSetupHelper.createResourceActionHrn(
                "orgId",
                "alice",
                "resource1",
                "read",
                "instance3",
            )

        val (resourceInstanceHrn4, actionHrn4) =
            DataSetupHelper.createResourceActionHrn(
                "orgId",
                "alice",
                "resource2",
                "read",
                "instance1",
            )

        val policy =
            PolicyBuilder(policyHrn)
                .withStatement(PolicyStatement(anyResourceInstanceHrn, actionHrn, PolicyStatement.Effect.allow))

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceInstanceHrn1, actionHrn1.replace("\\$", "$")),
            ),
        )

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceInstanceHrn2, actionHrn2.replace("\\$", "$")),
            ),
        )

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceInstanceHrn3, actionHrn3.replace("\\$", "$")),
            ),
        )

        Assertions.assertFalse(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceInstanceHrn4, actionHrn4.replace("\\$", "$")),
            ),
        )
    }

    @Test
    fun `Test policy- allow permission by regex match of action`() {
        val policyHrn = ResourceHrn("orgId", "alice", IamResources.POLICY, "policy1")
        val (resourceHrn, actionHrn) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "*", "read")
        val actionHrn2 = ActionHrn("orgId", "alice", "data1", "write").toString()
        val actionHrn3 = ActionHrn("orgId", "alice", "data1", "update").toString()
        val policy =
            PolicyBuilder(policyHrn)
                .withStatement(PolicyStatement(resourceHrn, actionHrn, PolicyStatement.Effect.allow))
        val resourceHrnTest = ResourceHrn("orgId", "alice", "data1", "data1instance").toString()

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrnTest, actionHrn.replace("\\$", "$")),
            ),
        )

        Assertions.assertFalse(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrnTest, actionHrn2.replace("\\$", "$")),
            ),
        )

        Assertions.assertFalse(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrnTest, actionHrn3.replace("\\$", "$")),
            ),
        )
    }

    @Test
    fun `Test policy- allow permission by partial regex match of action`() {
        val policyHrn = ResourceHrn("orgId", "alice", IamResources.POLICY, "policy1")
        val (resourceHrn, actionHrn) = DataSetupHelper.createResourceActionHrn("orgId", "alice", "data1", "prefix*")
        val actionHrn1 = ActionHrn("orgId", "alice", "data1", "prefixread").toString()
        val actionHrn2 = ActionHrn("orgId", "alice", "data1", "prefixwrite").toString()
        val actionHrn3 = ActionHrn("orgId", "alice", "data1", "prefixupdate").toString()
        val actionHrn4 = ActionHrn("orgId", "alice", "data1", "read").toString()
        val policy =
            PolicyBuilder(policyHrn)
                .withStatement(PolicyStatement(resourceHrn, actionHrn, PolicyStatement.Effect.allow))

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn, actionHrn1.replace("\\$", "$")),
            ),
        )

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn, actionHrn2.replace("\\$", "$")),
            ),
        )

        Assertions.assertTrue(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn, actionHrn3.replace("\\$", "$")),
            ),
        )

        Assertions.assertFalse(
            PolicyValidator.validate(
                policy.stream(),
                PolicyRequest(policyHrn.toString(), resourceHrn, actionHrn4.replace("\\$", "$")),
            ),
        )
    }

    @Test
    fun `Test concurrent validations for different principals, outcome- every decision matches its own policy`() {
        val alicePolicy = ResourceHrn("orgId", null, IamResources.POLICY, "alicePolicy")
        val bobPolicy = ResourceHrn("orgId", null, IamResources.POLICY, "bobPolicy")
        val (aliceResource, aliceAction) = DataSetupHelper.createResourceActionHrn("orgId", null, "data1", "read")
        val (bobResource, bobAction) = DataSetupHelper.createResourceActionHrn("orgId", null, "data2", "read")
        val alice =
            PolicyBuilder(alicePolicy)
                .withStatement(PolicyStatement(aliceResource, aliceAction, PolicyStatement.Effect.allow))
                .toString()
        val bob =
            PolicyBuilder(bobPolicy)
                .withStatement(PolicyStatement(bobResource, bobAction, PolicyStatement.Effect.allow))
                .toString()
        val aliceRead = PolicyRequest(alicePolicy.toString(), aliceResource, aliceAction.replace("\\$", "$"))
        val bobRead = PolicyRequest(bobPolicy.toString(), bobResource, bobAction.replace("\\$", "$"))

        val pool = Executors.newFixedThreadPool(16)
        try {
            val results =
                (0 until 4000).map { i ->
                    pool.submit(
                        Callable {
                            if (i % 2 == 0) {
                                // alice may read data1, and must never be allowed bob's data2
                                PolicyValidator.validate(alice.byteInputStream(), aliceRead) &&
                                    !PolicyValidator.validate(alice.byteInputStream(), bobRead)
                            } else {
                                PolicyValidator.validate(bob.byteInputStream(), bobRead) &&
                                    !PolicyValidator.validate(bob.byteInputStream(), aliceRead)
                            }
                        },
                    )
                }
            Assertions.assertTrue(results.all { it.get(1, TimeUnit.MINUTES) })
        } finally {
            pool.shutdownNow()
        }
    }
}
