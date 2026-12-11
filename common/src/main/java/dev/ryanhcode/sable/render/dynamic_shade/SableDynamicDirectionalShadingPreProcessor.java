package dev.ryanhcode.sable.render.dynamic_shade;

import foundry.veil.Veil;
import foundry.veil.api.client.render.shader.processor.ShaderPreProcessor;
import io.github.ocelot.glslprocessor.api.GlslInjectionPoint;
import io.github.ocelot.glslprocessor.api.GlslParser;
import io.github.ocelot.glslprocessor.api.GlslSyntaxException;
import io.github.ocelot.glslprocessor.api.node.GlslNode;
import io.github.ocelot.glslprocessor.api.node.GlslNodeList;
import io.github.ocelot.glslprocessor.api.node.GlslTree;
import io.github.ocelot.glslprocessor.api.node.expression.GlslAssignmentNode;
import io.github.ocelot.glslprocessor.api.node.expression.GlslOperationNode;
import io.github.ocelot.glslprocessor.api.node.function.GlslInvokeFunctionNode;
import io.github.ocelot.glslprocessor.api.node.variable.GlslVariableNode;
import io.github.ocelot.glslprocessor.lib.anarres.cpp.LexerException;

import java.io.IOException;

import java.util.List;

public class SableDynamicDirectionalShadingPreProcessor implements ShaderPreProcessor {

    @Override
    public void modify(final Context ctx, final GlslTree tree) throws GlslSyntaxException, IOException, LexerException {
        if (tree.field("SableEyePosition").isPresent()) return;
        if (!SableDynamicDirectionalShading.isEnabled()) {
            return;
        }

        if (!dev.ryanhcode.sable.port.SableShaderKinds.block(ctx)) return;
        if (ctx.isFragment()) {
            ctx.include(tree, Veil.veilPath("light"), IncludeOverloadStrategy.SOURCE);
            tree.getBody().add(GlslInjectionPoint.BEFORE_MAIN, GlslParser.parseExpression("in vec3 SableEyePosition;"));
            tree.getBody().add(GlslInjectionPoint.BEFORE_MAIN, GlslParser.parseExpression("uniform mat3 SableViewInverse;"));
            tree.getBody().add(GlslInjectionPoint.BEFORE_MAIN, GlslParser.parseExpression("uniform float SableEnableNormalLighting;"));
            tree.mainFunction().orElseThrow().getBody().add(GlslParser.parseExpression("if (SableEnableNormalLighting > 0.0) { vec3 n = cross(dFdx(SableEyePosition), dFdy(SableEyePosition)); if (dot(n,n) > 0.00000001) { n = normalize(SableViewInverse * n); fragColor.rgb *= block_brightness(gl_FrontFacing ? n : -n); } }"));
            return;
        }
        if (!ctx.isVertex()) return;
        tree.getBody().add(GlslInjectionPoint.BEFORE_MAIN, GlslParser.parseExpression("out vec3 SableEyePosition;"));
        tree.mainFunction().orElseThrow().getBody().add(GlslParser.parseExpression("SableEyePosition = (ModelViewMat * vec4(pos, 1.0)).xyz;"));
        ctx.include(tree, Veil.veilPath("light"), IncludeOverloadStrategy.SOURCE);

        tree.getBody().add(GlslInjectionPoint.BEFORE_MAIN, GlslParser.parseExpression("uniform float SableEnableNormalLighting;"));
        tree.getBody().add(GlslInjectionPoint.BEFORE_MAIN, GlslParser.parseExpression("uniform float SableSkyLightScale = 1.0;"));

        final GlslNodeList mainFunctionBody = tree.mainFunction().orElseThrow().getBody();
        assert mainFunctionBody != null;
        for (int i = 0; i < mainFunctionBody.size(); i++) {
            final GlslNode node = mainFunctionBody.get(i);

            if (node instanceof final GlslAssignmentNode assignmentNode && assignmentNode.getOperand() == GlslAssignmentNode.Operand.EQUAL) {
                // We can be for sure it's an assignment. Now let's check that it's calling
                // sample_lightmap
                final GlslNode second = assignmentNode.getSecond();

                if (second instanceof final GlslOperationNode operationNode && operationNode.getOperand() == GlslOperationNode.Operand.MULTIPLY) {
                    if (operationNode.getSecond() instanceof final GlslInvokeFunctionNode invokeNode && invokeNode.getHeader() instanceof final GlslVariableNode variableNode && variableNode.getName().equals("sample_lightmap")) {
                        final List<GlslNode> replacementNodes = GlslParser.parseExpressionList("vertexColor = Color * sample_lightmap(Sampler2, ivec2(UV2 * vec2(1.0, SableSkyLightScale)));");

                        mainFunctionBody.set(i, replacementNodes.getFirst());

                        for (int j = 1; j < replacementNodes.size(); j++) {
                            mainFunctionBody.add(i + j, replacementNodes.get(j));
                        }

                        break;
                    }
                }
            }
        }
    }
}
